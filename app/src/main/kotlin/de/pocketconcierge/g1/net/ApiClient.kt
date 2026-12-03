package de.pocketconcierge.g1.net

import de.pocketconcierge.g1.card.Card
import de.pocketconcierge.g1.card.CardParser
import de.pocketconcierge.g1.session.Interaction
import de.pocketconcierge.g1.tiles.TileEnvelope
import de.pocketconcierge.g1.tiles.TileParser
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
import okhttp3.Headers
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
 * Abruf mit Formatweiche (Vertrag tiles-1 § 3): [tiles] = der Server hat `X-PDC-Format: tiles-1` geantwortet,
 * dann stehen Hüllen in [envelopes], sonst Karten-JSON in [cards]. [bestand] fehlt bei alten Servern (null).
 */
data class FeedInbox(
    val tiles: Boolean,
    val cards: List<Card>,
    val envelopes: List<TileEnvelope>,
    val next: Long,
    val bestand: Set<Long>?,
)

/** Ereignisse aus /events mit Formatweiche. [Format] kommt zuerst, beim Öffnen des Stroms. */
sealed interface FeedEvent {
    data class Format(val tiles: Boolean) : FeedEvent
    data class LegacyCard(val card: Card) : FeedEvent
    data class Envelope(val envelope: TileEnvelope) : FeedEvent
    data class Bestand(val ids: Set<Long>) : FeedEvent
    data class Removed(val id: Long?, val key: String?) : FeedEvent
}

/** Kopplung mit Gerätecode (Server-Spec 023, Vertrag geraete-api.md). */
data class PairingStart(val secret: String, val code: String, val ttlSeconds: Int, val intervalSeconds: Int)

sealed interface PairingResult {
    data object Pending : PairingResult
    data class Done(val key: String, val device: String?, val name: String?) : PairingResult
    data object Expired : PairingResult
}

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

    // ------------------------------------------------------------ Format tiles-1

    /** /inbox mit `X-PDC-Format: tiles-1`; die Antwort entscheidet über das Format. */
    suspend fun inboxFeed(since: Long, limit: Int = 20): FeedInbox {
        val req = request(url("inbox", "since" to since.toString(), "limit" to limit.toString()))
            .header(FORMAT_HEADER, TILES).get().build()
        val (o, headers) = callJsonWithHeaders(req)
        val tiles = headers[FORMAT_HEADER] == TILES
        val list = (o["cards"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        val next = (o["next"] as? JsonPrimitive)?.longOrNull ?: since
        val bestand = ids(o["bestand"])
        return if (tiles) FeedInbox(true, emptyList(), list.mapNotNull(TileParser::envelope), next, bestand)
        else FeedInbox(false, list.mapNotNull(CardParser::fromJson), emptyList(), next, bestand)
    }

    /**
     * /events mit `X-PDC-Format: tiles-1` (Kopf und `?format=tiles-1`). Ereignisse `card`, `bestand`, `entfernt`.
     * Zuerst kommt [FeedEvent.Format] aus dem Antwortkopf; danach je nach Format Hüllen oder Karten.
     */
    fun feed(since: Long): Flow<FeedEvent> = callbackFlow {
        val req = request(url("events", "since" to since.toString(), "format" to TILES))
            .header("Accept", "text/event-stream")
            .header(FORMAT_HEADER, TILES)
            .get().build()
        var tiles = false
        val listener = object : EventSourceListener() {
            override fun onOpen(eventSource: EventSource, response: Response) {
                tiles = response.header(FORMAT_HEADER) == TILES
                if (trySendBlocking(FeedEvent.Format(tiles)).isFailure) eventSource.cancel()
            }

            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                val ev: FeedEvent? = when (type ?: "card") {
                    "card" -> if (tiles) TileParser.envelope(data)?.let { FeedEvent.Envelope(it) }
                    else FeedEvent.LegacyCard(CardParser.parse(data, id?.toLongOrNull()))
                    "bestand" -> parseObject(data)?.let { ids(it["ids"]) }?.let { FeedEvent.Bestand(it) }
                    "entfernt" -> parseObject(data)?.let {
                        FeedEvent.Removed((it["id"] as? JsonPrimitive)?.longOrNull, (it["key"] as? JsonPrimitive)?.contentOrNull)
                    }
                    else -> null
                }
                // wie events(): bei langsamer Verarbeitung warten statt verlieren
                if (ev != null && trySendBlocking(ev).isFailure) eventSource.cancel()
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

    private fun parseObject(data: String): JsonObject? = try {
        json.parseToJsonElement(data) as? JsonObject
    } catch (e: Exception) {
        null
    }

    private fun ids(e: Any?): Set<Long>? = (e as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.longOrNull }?.toSet()

    // ------------------------------------------------------------ Kopplung (ohne Schlüssel)

    /** `POST /geraet/v1/kopplung`: Code für die Bestätigung auf /karten/ holen. */
    suspend fun pairingStart(art: String = "g1", name: String = "G1 Communicator"): PairingStart {
        val body = buildJsonObject { put("art", art); put("name", name) }.toString()
        val o = callJson(request(url("geraet/v1/kopplung"), auth = false).post(body.toRequestBody(JSON)).build())
        val secret = (o["kopplung"] as? JsonPrimitive)?.contentOrNull
        val code = (o["code"] as? JsonPrimitive)?.contentOrNull
        if (secret.isNullOrBlank() || code.isNullOrBlank()) throw IOException("Antwort des Servers unlesbar")
        return PairingStart(
            secret, code,
            ttlSeconds = (o["ablauf"] as? JsonPrimitive)?.intOrNull ?: 600,
            intervalSeconds = ((o["intervall"] as? JsonPrimitive)?.intOrNull ?: 5).coerceIn(1, 60),
        )
    }

    /** `POST /geraet/v1/kopplung/abholen`: 202 = offen, 200 = Schlüssel, 410 = abgelaufen bzw. abgeholt. */
    suspend fun pairingFetch(secret: String): PairingResult {
        val body = buildJsonObject { put("kopplung", secret) }.toString()
        val o = try {
            callJson(request(url("geraet/v1/kopplung/abholen"), auth = false).post(body.toRequestBody(JSON)).build())
        } catch (e: ApiException) {
            if (e.status == 410) return PairingResult.Expired
            throw e
        }
        val key = (o["schluessel"] as? JsonPrimitive)?.contentOrNull
        return if (key.isNullOrBlank()) PairingResult.Pending
        else PairingResult.Done(key, (o["geraet"] as? JsonPrimitive)?.contentOrNull, (o["name"] as? JsonPrimitive)?.contentOrNull)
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

    private suspend fun callJson(req: Request): JsonObject = callJsonWithHeaders(req).first

    private suspend fun callJsonWithHeaders(req: Request): Pair<JsonObject, Headers> = withContext(Dispatchers.IO) {
        val (body, headers) = execute(http.newCall(req))
        try {
            json.parseToJsonElement(body.ifBlank { "{}" }).jsonObject to headers
        } catch (e: Exception) {
            throw IOException("Antwort des Servers unlesbar")
        }
    }

    private suspend fun execute(call: Call): Pair<String, Headers> = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val text = try { it.body.string() } catch (e: IOException) { cont.resumeWithException(e); return }
                    if (!it.isSuccessful) cont.resumeWithException(ApiException(it.code, describe(it.code)))
                    else cont.resume(text to it.headers)
                }
            }
        })
    }

    companion object {
        const val CHUNK_MAX = 64 * 1024
        const val FORMAT_HEADER = "X-PDC-Format"
        const val TILES = "tiles-1"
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
            410 -> "Karte nicht mehr aktuell (410)"
            413 -> "Zu groß (413)"
            429 -> "Zu viele Anfragen, später erneut (429)"
            in 500..599 -> "Serverfehler ($status)"
            else -> "HTTP $status"
        }
    }
}
