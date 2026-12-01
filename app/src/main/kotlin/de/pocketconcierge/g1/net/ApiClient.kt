package de.pocketconcierge.g1.net

import de.pocketconcierge.g1.card.Card
import de.pocketconcierge.g1.card.CardParser
import de.pocketconcierge.g1.session.Interaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Fehler der Geräte-API mit HTTP-Status und deutschem Hinweis für die Anzeige. */
class ApiException(val status: Int, message: String) : IOException(message)

data class Health(val ok: Boolean, val agent: String?, val stt: String?, val access: String?) {
    val sttReady: Boolean get() = !stt.isNullOrBlank() && stt != "none"
}

data class Inbox(val cards: List<Card>, val next: Long)

data class RecStatus(val have: List<Int>, val status: String?)

/**
 * Geräte-API des Pocket Concierge (docs/kontext/02-geraete-api.md). Nur HTTPS, Token als `X-Token`.
 * Das Token wird nie geloggt (kein HttpLoggingInterceptor).
 */
class ApiClient(
    baseUrl: String,
    private val token: String,
    client: OkHttpClient = defaultClient(),
    allowHttp: Boolean = false,
) {
    val base: HttpUrl = parseBase(baseUrl, allowHttp)
    private val http = client
    private val sseClient = client.newBuilder().readTimeout(0, TimeUnit.MILLISECONDS).build()
    private val json = Json { ignoreUnknownKeys = true }

    private fun url(path: String, vararg query: Pair<String, String>): HttpUrl {
        val b = base.newBuilder()
        path.trim('/').split('/').filter { it.isNotEmpty() }.forEach { b.addPathSegment(it) }
        query.forEach { (k, v) -> b.addQueryParameter(k, v) }
        return b.build()
    }

    private fun request(u: HttpUrl, auth: Boolean = true): Request.Builder =
        Request.Builder().url(u).apply { if (auth) header("X-Token", token) }

    suspend fun health(): Health {
        val o = callJson(request(url("health"), auth = false).get().build())
        return Health(
            ok = (o["ok"] as? JsonPrimitive)?.booleanOrNull == true,
            agent = (o["agent"] as? JsonPrimitive)?.contentOrNull,
            stt = (o["stt"] as? JsonPrimitive)?.contentOrNull,
            access = (o["access"] as? JsonPrimitive)?.contentOrNull,
        )
    }

    suspend fun inbox(since: Long, limit: Int = 20): Inbox {
        val o = callJson(request(url("inbox", "since" to since.toString(), "limit" to limit.toString())).get().build())
        val cards = (o["cards"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.let(CardParser::fromJson) }
        val next = (o["next"] as? JsonPrimitive)?.longOrNull ?: since
        return Inbox(cards, next)
    }

    suspend fun taskText(text: String): String? {
        val o = callJson(request(url("task-text")).post(text.toRequestBody(TEXT)).build())
        return (o["job"] as? JsonPrimitive)?.contentOrNull
    }

    suspend fun interaction(i: Interaction): String? {
        val body = buildJsonObject {
            put("id", i.id)
            i.card?.let { put("card", it) }
            put("action", i.action)
            i.value?.let { put("value", it) }
            i.item?.let { put("item", it) }
        }.toString()
        val o = callJson(request(url("interaction")).post(body.toRequestBody(JSON)).build())
        return (o["job"] as? JsonPrimitive)?.contentOrNull
    }

    suspend fun putChunk(recId: String, n: Int, bytes: ByteArray) {
        require(bytes.size <= CHUNK_MAX) { "Stück zu groß" }
        callJson(request(url("rec/$recId/chunk/$n")).put(bytes.toRequestBody(OCTET)).build())
    }

    suspend fun recStatus(recId: String): RecStatus {
        val o = callJson(request(url("rec/$recId")).get().build())
        val have = (o["have"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.intOrNull }
        return RecStatus(have, (o["status"] as? JsonPrimitive)?.contentOrNull)
    }

    suspend fun recDone(recId: String, chunks: Int, rate: Int = 16000) {
        val body = buildJsonObject {
            put("rate", rate)
            put("chunks", chunks)
            put("format", "s16le")
        }.toString()
        callJson(request(url("rec/$recId/done")).post(body.toRequestBody(JSON)).build())
    }

    /** Server-Sent Events ab since. Ereignisse: Karten; Ende mit Fehler bei Abbruch. */
    fun events(since: Long): Flow<Card> = callbackFlow {
        val req = request(url("events", "since" to since.toString()))
            .header("Accept", "text/event-stream")
            .get().build()
        val listener = object : EventSourceListener() {
            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                if (type != null && type != "card") return
                // OkHttp ruft dies auf seinem IO-Thread auf: bei langsamer Persistenz warten,
                // statt Karten zu verlieren und später einen höheren Cursor zu speichern.
                if (trySendBlocking(CardParser.parse(data, id?.toLongOrNull())).isFailure) {
                    eventSource.cancel()
                }
            }

            override fun onClosed(eventSource: EventSource) {
                close(IOException("Stream beendet"))
            }

            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                val status = response?.code ?: 0
                close(if (status != 0) ApiException(status, describe(status)) else (t ?: IOException("Stream abgebrochen")))
            }
        }
        val source = EventSources.createFactory(sseClient).newEventSource(req, listener)
        awaitClose { source.cancel() }
    }

    private suspend fun callJson(req: Request): JsonObject = withContext(Dispatchers.IO) {
        val body = execute(http.newCall(req))
        try {
            json.parseToJsonElement(body.ifBlank { "{}" }).jsonObject
        } catch (e: Exception) {
            throw IOException("Antwort des Servers unlesbar")
        }
    }

    private suspend fun execute(call: Call): String = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val text = try { it.body.string() } catch (e: IOException) { cont.resumeWithException(e); return }
                    if (!it.isSuccessful) cont.resumeWithException(ApiException(it.code, describe(it.code)))
                    else cont.resume(text)
                }
            }
        })
    }

    companion object {
        const val CHUNK_MAX = 64 * 1024
        private val JSON = "application/json".toMediaType()
        private val TEXT = "text/plain; charset=utf-8".toMediaType()
        private val OCTET = "application/octet-stream".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        /** Server-Adresse prüfen: nur https, ohne Pfad, Abfrage oder Benutzerdaten. */
        fun parseBase(s: String, allowHttp: Boolean = false): HttpUrl {
            val u = s.trim().trimEnd('/').toHttpUrlOrNull() ?: throw IllegalArgumentException("Adresse ungültig")
            require(u.scheme == "https" || allowHttp) { "Nur HTTPS-Adressen erlaubt" }
            require(u.username.isEmpty() && u.password.isEmpty()) { "Adresse ohne Benutzerdaten angeben" }
            require(u.query == null && u.fragment == null) { "Adresse ohne ? oder # angeben" }
            return u.newBuilder().encodedPath("/").build().takeIf { u.encodedPath == "/" || u.encodedPath.isEmpty() }
                ?: throw IllegalArgumentException("Adresse ohne Pfad angeben")
        }

        fun describe(status: Int): String = when (status) {
            401 -> "Token falsch (401)"
            403 -> "Kein Zugang: Tailscale-Konto nicht freigegeben (403)"
            404 -> "Nicht gefunden (404)"
            409 -> "Aufnahme unvollständig (409)"
            413 -> "Zu groß (413)"
            in 500..599 -> "Serverfehler ($status)"
            else -> "HTTP $status"
        }
    }
}
