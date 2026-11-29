package de.pocketconcierge.g1.render

import de.pocketconcierge.g1.TestAssets
import de.pocketconcierge.g1.card.Card
import de.pocketconcierge.g1.card.CardParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Regressions-Goldens des Kotlin-Renderers (PBM unter src/test/resources/golden).
 * Neu erzeugen: ./gradlew testDebugUnitTest -Pg1.updateGolden=true, dann Bilder ansehen und einchecken.
 * Abgleich mit server/web/render.js: siehe docs/offene-fragen.md.
 */
class RendererGoldenTest {
    private val r = TestAssets.renderer

    private val cards = mapOf(
        "status" to """{"id":1,"title":"Läuft","kind":"status","elements":[{"t":"text","s":"Ich suche *Zugverbindungen* nach Berlin …"},{"t":"bar","value":0.4,"label":"Fortschritt"}]}""",
        "result" to """{"id":2,"title":"Zug nach Berlin","kind":"result","elements":[{"t":"icon","tile":2},{"t":"kv","k":"Abfahrt","val":"14:05"},{"t":"kv","k":"Gleis","val":"7"},{"t":"sep"},{"t":"list","items":["ICE 1234","_Umstieg_ in Halle"]}]}""",
        "checklist" to """{"id":3,"title":"Einkauf","elements":[{"t":"checklist","items":[{"id":"m","s":"Milch","done":false},{"id":"b","s":"Brot","done":true},{"id":"e","s":"Eier","done":false}]}],"choices":[{"label":"Alles erledigt","value":"done"}]}""",
        "long" to """{"id":4,"title":"Ein sehr langer Titel der abgeschnitten werden muss weil er nicht passt","kind":"question","elements":[{"t":"text","s":"${"Wort ".repeat(160)}"},{"t":"unbekannt"}]}""",
    )

    private fun card(k: String): Card = CardParser.parse(cards.getValue(k))

    private fun check(name: String, b: Bitmap1) {
        val f = File(TestAssets.goldenDir, "$name.pbm")
        val actual = TestAssets.toPbm(b)
        if (TestAssets.update || !f.exists()) {
            f.parentFile?.mkdirs()
            f.writeBytes(actual)
            if (!TestAssets.update) throw AssertionError("Golden $name fehlte und wurde angelegt; bitte prüfen und erneut ausführen")
            return
        }
        assertTrue("Bild $name weicht vom Golden ab", f.readBytes().contentEquals(actual))
    }

    private val nav = NavInfo(1, 4, "live")

    @Test fun goldens() {
        for (k in cards.keys) {
            for (p in RenderProfile.entries) {
                check("${k}_${p.width}x${p.height}", r.render(p, card(k), ViewState(), nav).bitmap)
            }
        }
        check("empty_576x136", r.render(RenderProfile.G1_576X136, null, ViewState(), NavInfo(0, 0, "Server verbunden")).bitmap)
        check("checklist_actions_576x136", r.render(RenderProfile.G1_576X136, card("checklist"), ViewState(focus = 1, actionsOpen = true, actionFocus = 1), nav).bitmap)
        check("checklist_pending_400x240", r.render(RenderProfile.CARD_400X240, card("checklist"), ViewState(pending = mapOf("m" to "check")), nav).bitmap)
        check("recording_576x136", r.render(RenderProfile.G1_576X136, card("result"), ViewState(), nav.copy(recording = "● Aufnahme 3 s")).bitmap)
    }

    @Test fun sizesAndPaging() {
        val g = r.render(RenderProfile.G1_576X136, card("long"), ViewState(), nav)
        assertEquals(576, g.bitmap.width); assertEquals(136, g.bitmap.height)
        assertTrue(g.pageCount > 1)
        val p2 = r.render(RenderProfile.G1_576X136, card("long"), ViewState(page = 1), nav)
        assertTrue(!g.bitmap.contentEquals(p2.bitmap))
        val big = r.render(RenderProfile.CARD_400X240, card("long"), ViewState(), nav)
        assertTrue(big.contentHeight > 196)
    }

    @Test fun actionsOrder() {
        val res = r.render(RenderProfile.G1_576X136, card("checklist"), ViewState(focus = 1), nav)
        assertEquals(listOf("Wieder offen: Brot", "Alles erledigt"), res.actions.map { it.label })
    }

    @Test fun textFallbackFitsFiveLines() {
        for (k in cards.keys) {
            val t = TextFallback.format(card(k), ViewState(), nav)
            val lines = t.split('\n')
            assertTrue("$k: ${lines.size} Zeilen", lines.size <= TextFallback.LINES)
            assertTrue(lines.all { it.length <= TextFallback.COLS })
        }
    }
}
