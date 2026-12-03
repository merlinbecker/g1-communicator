package de.pocketconcierge.g1.tiles

import de.pocketconcierge.g1.TestAssets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TilemapTest {
    private val tm = TestAssets.tilemap

    @Test fun readsContract() {
        assertEquals(50, tm.columns)
        assertEquals(15, tm.rows)
        assertEquals(8, tm.cellW)
        assertEquals(16, tm.cellH)
        for (g in listOf("box-open", "box-done", "box-pending", "rule-mid", "frame-tl", "info", "now")) {
            assertNotEquals("Glyph $g fehlt", 0, tm.glyph(g))
        }
    }

    @Test fun textUsesFontsAndChars() {
        val regular = tm.fonts.getValue("regular")
        val bold = tm.fonts.getValue("bold")
        val a = tm.chars.indexOf('A'.code)
        assertEquals(regular + a, tm.text("A")[0])
        assertEquals(bold + a, tm.text("A", bold = true)[0])
        assertEquals("A", tm.charOf(regular + a))
        assertEquals("A", tm.charOf((bold + a) or 0x1000))
        assertEquals(" ", tm.charOf(0))
        assertNull(tm.charOf(tm.glyph("box-open")))
    }

    @Test fun accentFallbackAndReplacement() {
        // é fehlt in der Schrift → e (NFD); ein Zeichen ohne Grundbuchstaben → U+FFFD
        assertEquals(tm.text("e")[0], tm.text("é")[0])
        assertEquals(tm.text("�")[0], tm.text("中")[0])
        // Umlaute sind enthalten
        assertEquals("Ä", tm.charOf(tm.text("Ä")[0]))
    }

    @Test fun cellZeroIsEmptyAndGlyphsHaveInk() {
        for (y in 0 until 16) for (x in 0 until 8) assertFalse(tm.ink(0, x, y))
        assertFalse(tm.ink(50 * 15 + 1, 0, 0))
        val box = tm.glyph("box-open")
        assertTrue((0 until 16).any { y -> (0 until 8).any { x -> tm.ink(box, x, y) } })
    }
}
