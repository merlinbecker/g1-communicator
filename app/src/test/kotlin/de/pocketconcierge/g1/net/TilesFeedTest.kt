package de.pocketconcierge.g1.net

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

/** Formatweiche tiles-1 und Kopplung mit Gerätecode (Spec 002) gegen einen Testserver. */
class TilesFeedTest {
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

    private fun api(token: String = "pkd_BEISPIEL") = ApiClient(server.url("/").toString(), token, allowHttp = true)

    private fun json(s: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(s)

    private val envelope = """{"id":812,"key":"heute-x","ansicht":"basis","r":{"v":1,"w":2,"h":1,"t":[0,4096]}}"""

    @Test fun inboxWithTilesHeader() = runBlocking {
        handler = { json("""{"cards":[$envelope],"next":812,"bestand":[812]}""").setHeader("X-PDC-Format", "tiles-1") }
        val r = api().inboxFeed(5)
        assertTrue(r.tiles)
        assertEquals(listOf(812L), r.envelopes.map { it.id })
        assertEquals(setOf(812L), r.bestand)
        assertEquals(812L, r.next)
        assertEquals("tiles-1", requests[0].getHeader("X-PDC-Format"))
        assertEquals("pkd_BEISPIEL", requests[0].getHeader("X-Token"))
    }

    @Test fun inboxOldServerFallsBackToCards() = runBlocking {
        handler = { json("""{"cards":[{"id":4,"title":"A"}],"next":4}""") }
        val r = api().inboxFeed(0)
        assertEquals(false, r.tiles)
        assertEquals(listOf(4L), r.cards.map { it.id })
        assertNull(r.bestand)
    }

    @Test fun feedParsesEnvelopesBestandAndRemoved() = runBlocking {
        handler = {
            MockResponse().setHeader("Content-Type", "text/event-stream").setHeader("X-PDC-Format", "tiles-1").setBody(
                "retry: 3000\n\nid: 812\nevent: card\ndata: $envelope\n\n" +
                    "event: bestand\ndata: {\"ids\":[812]}\n\n: ping\n\n" +
                    "event: entfernt\ndata: {\"key\":\"notiz-17\",\"id\":1200}\n\n",
            )
        }
        val ev = api().feed(800).take(4).toList()
        assertEquals(FeedEvent.Format(true), ev[0])
        assertEquals(812L, (ev[1] as FeedEvent.Envelope).envelope.id)
        assertEquals(FeedEvent.Bestand(setOf(812L)), ev[2])
        assertEquals(FeedEvent.Removed(1200L, "notiz-17"), ev[3])
        val url = requests[0].requestUrl!!
        assertEquals("800", url.queryParameter("since"))
        assertEquals("tiles-1", url.queryParameter("format"))
        assertEquals("tiles-1", requests[0].getHeader("X-PDC-Format"))
    }

    @Test fun feedOldServerSendsCards() = runBlocking {
        handler = {
            MockResponse().setHeader("Content-Type", "text/event-stream").setBody("id: 9\nevent: card\ndata: {\"id\":9,\"title\":\"X\"}\n\n")
        }
        val ev = api().feed(0).take(2).toList()
        assertEquals(FeedEvent.Format(false), ev[0])
        assertEquals(9L, (ev[1] as FeedEvent.LegacyCard).card.id)
    }

    @Test fun pairingStartAndFetch() = runBlocking {
        var polls = 0
        handler = { r ->
            when (r.requestUrl!!.encodedPath) {
                "/geraet/v1/kopplung" -> json("""{"kopplung":"GEHEIM_BEISPIEL","code":"ABCD2345","ablauf":600,"intervall":5}""")
                "/geraet/v1/kopplung/abholen" -> when (polls++) {
                    0 -> json("""{"zustand":"offen"}""").setResponseCode(202)
                    1 -> json("""{"schluessel":"pkd_BEISPIEL","geraet":"g1","name":"G1 Communicator"}""")
                    else -> MockResponse().setResponseCode(410)
                }
                else -> MockResponse().setResponseCode(404)
            }
        }
        val c = api(token = "")
        val start = c.pairingStart()
        assertEquals("ABCD2345", start.code)
        assertEquals(5, start.intervalSeconds)
        assertEquals("""{"art":"g1","name":"G1 Communicator"}""", requests[0].body.readUtf8())
        assertNull(requests[0].getHeader("X-Token"))
        assertEquals(PairingResult.Pending, c.pairingFetch(start.secret))
        assertEquals(PairingResult.Done("pkd_BEISPIEL", "g1", "G1 Communicator"), c.pairingFetch(start.secret))
        assertEquals(PairingResult.Expired, c.pairingFetch(start.secret))
        assertEquals("""{"kopplung":"GEHEIM_BEISPIEL"}""", requests[1].body.readUtf8())
    }

    @Test fun pairingErrorsCarryStatus() = runBlocking {
        handler = { MockResponse().setResponseCode(429) }
        val e = runCatching { api(token = "").pairingStart() }.exceptionOrNull() as ApiException
        assertEquals(429, e.status)
    }
}
