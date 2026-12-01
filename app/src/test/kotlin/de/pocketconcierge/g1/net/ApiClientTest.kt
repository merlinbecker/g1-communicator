package de.pocketconcierge.g1.net

import de.pocketconcierge.g1.audio.RecordingStore
import de.pocketconcierge.g1.audio.RecordingUploader
import de.pocketconcierge.g1.session.Interaction
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.collect
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

class ApiClientTest {
    private lateinit var server: MockWebServer
    private val requests = CopyOnWriteArrayList<RecordedRequest>()
    private var handler: (RecordedRequest) -> MockResponse = { MockResponse().setResponseCode(404) }

    @Before fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requests += request
                return handler(request)
            }
        }
        server.start()
    }

    @After fun tearDown() = server.shutdown()

    private fun api() = ApiClient(server.url("/").toString(), "TOKEN_HIER", allowHttp = true)

    private fun json(s: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(s)

    @Test fun onlyHttpsWithoutPath() {
        ApiClient.parseBase("https://example.ts.net")
        ApiClient.parseBase("https://example.ts.net/")
        assertThrows(IllegalArgumentException::class.java) { ApiClient.parseBase("http://example.ts.net") }
        assertThrows(IllegalArgumentException::class.java) { ApiClient.parseBase("https://example.ts.net/pfad") }
        assertThrows(IllegalArgumentException::class.java) { ApiClient.parseBase("https://user:pw@example.ts.net") }
        assertThrows(IllegalArgumentException::class.java) { ApiClient.parseBase("kein url") }
    }

    @Test fun healthWithoutTokenInboxWithToken() = runBlocking {
        handler = {
            when (it.requestUrl!!.encodedPath) {
                "/health" -> json("""{"ok":true,"agent":"claude","stt":"whisper","access":"tailscale"}""")
                "/inbox" -> json("""{"cards":[{"id":4,"title":"A"},{"id":5,"title":"B"}],"next":5}""")
                else -> MockResponse().setResponseCode(404)
            }
        }
        val h = api().health()
        assertTrue(h.ok); assertTrue(h.sttReady)
        val inbox = api().inbox(3, 20)
        assertEquals(listOf(4L, 5L), inbox.cards.map { it.id })
        assertEquals(null, requests[0].getHeader("X-Token"))
        assertEquals("TOKEN_HIER", requests[1].getHeader("X-Token"))
        assertEquals("3", requests[1].requestUrl!!.queryParameter("since"))
    }

    @Test fun errorsCarryStatus() = runBlocking {
        handler = { MockResponse().setResponseCode(401) }
        val e = runCatching { api().inbox(0) }.exceptionOrNull() as ApiException
        assertEquals(401, e.status)
        assertEquals("Token falsch (401)", e.message)
    }

    @Test fun interactionBody() = runBlocking {
        handler = { json("""{"ok":true,"job":"j9"}""") }
        val job = api().interaction(Interaction("g1-000000000001", 7, "check", item = "m", label = "vorgemerkt"))
        assertEquals("j9", job)
        val body = requests[0].body.readUtf8()
        assertEquals("""{"id":"g1-000000000001","card":7,"action":"check","item":"m"}""", body)
    }

    @Test fun burstWithSlowPersistenceLosesNoCards() = runBlocking {
        val count = 300 // deutlich mehr als der callbackFlow-Puffer
        handler = {
            MockResponse().setHeader("Content-Type", "text/event-stream").setBody(
                (1..count).joinToString("") { "id: $it\nevent: card\ndata: {\"id\":$it,\"title\":\"Karte\"}\n\n" },
            )
        }
        val received = mutableListOf<Long>()
        withTimeout(10_000) {
            api().events(0).take(count).collect { card ->
                delay(2) // langsames Speichern auf dem Handy nachbilden
                received += card.id!!
            }
        }
        assertEquals((1L..count.toLong()).toList(), received)
    }

    @Test fun eventsStreamCards() = runBlocking {
        handler = {
            MockResponse().setHeader("Content-Type", "text/event-stream")
                .setBody("id: 8\nevent: card\ndata: {\"id\":8,\"title\":\"Neu\"}\n\n: ping\n\nid: 9\ndata: {\"id\":9,\"title\":\"X\"}\n\n")
        }
        val cards = api().events(7).take(2).toList()
        assertEquals(listOf(8L, 9L), cards.map { it.id })
        assertEquals("7", requests[0].requestUrl!!.queryParameter("since"))
    }

    @Test fun uploadResumesAndCompletes() = runBlocking {
        val put = mutableListOf<Int>()
        var doneCalls = 0
        handler = { r ->
            val p = r.requestUrl!!.encodedPath
            when {
                r.method == "GET" && p == "/rec/g1-abc" -> json("""{"have":[0]}""")
                r.method == "PUT" -> { put += p.substringAfterLast('/').toInt(); json("""{"ok":true}""") }
                p.endsWith("/done") -> { doneCalls++; json("""{"ok":true,"job":"j"}""") }
                else -> MockResponse().setResponseCode(404)
            }
        }
        val data = ByteArray(RecordingStore.CHUNK * 2 + 10)
        RecordingUploader(api()).upload("g1-abc", data)
        assertEquals(listOf(1, 2), put)
        assertEquals(1, doneCalls)
        val done = requests.last().body.readUtf8()
        assertTrue(done.contains("\"chunks\":3"))
        assertFalse(requests.any { it.method == "PUT" && it.bodySize > ApiClient.CHUNK_MAX })
    }

    @Test fun uploadResendsMissingOn409() = runBlocking {
        var done = 0
        var status = 0
        val put = mutableListOf<Int>()
        handler = { r ->
            val p = r.requestUrl!!.encodedPath
            when {
                r.method == "GET" -> if (status++ == 0) MockResponse().setResponseCode(404) else json("""{"have":[1]}""")
                r.method == "PUT" -> { put += p.substringAfterLast('/').toInt(); json("{}") }
                else -> if (done++ == 0) MockResponse().setResponseCode(409) else json("{}")
            }
        }
        RecordingUploader(api()).upload("g1-x", ByteArray(RecordingStore.CHUNK + 2))
        assertEquals(listOf(0, 1, 0), put)
        assertEquals(2, done)
    }
}
