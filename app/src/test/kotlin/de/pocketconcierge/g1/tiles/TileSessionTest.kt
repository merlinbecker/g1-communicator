package de.pocketconcierge.g1.tiles

import de.pocketconcierge.g1.TestAssets
import de.pocketconcierge.g1.input.Command
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TileSessionTest {
    private val composer = TestAssets.composer
    private var n = 0
    private fun session() = TileSession(composer, newId = { "g1-test-${++n}" })

    private fun raw(name: String) = Json.parseToJsonElement(File(TestAssets.tilesDir, "$name.json").readText()).jsonObject

    /** Hülle aus einer Testdatei mit anderer id/key/job. */
    private fun env(name: String, id: Long, key: String? = null, job: String? = null): TileEnvelope {
        val o = raw(name).toMutableMap()
        o["id"] = JsonPrimitive(id)
        if (key != null) o["key"] = JsonPrimitive(key)
        if (job != null) o["job"] = JsonPrimitive(job)
        return TileParser.envelope(JsonObject(o))!!
    }

    @Test fun parserIsLenient() {
        assertNull(TileParser.envelope("kaputt"))
        assertNull(TileParser.envelope("""{"id":1}"""))
        assertNull(TileParser.envelope("""{"id":1,"r":{"v":1,"w":0,"h":1,"t":[]}}"""))
        val e = TileParser.envelope("""{"id":7,"ansicht":"basis","r":{"v":1,"w":3,"h":2,"t":[1,2],"f":[{"y":0,"x":0,"w":3},{"y":1,"x":0,"w":3,"close":true}],"fix":[1]}}""")!!
        assertEquals(7L, e.id)
        assertTrue(e.isBase)
        assertEquals(listOf(1, 2, 0, 0, 0, 0), e.raster.t.toList()) // fehlende Zellen = 0
        assertEquals(1, e.raster.targets.size) // Ziel ohne a und ohne close fällt weg
        assertEquals(1, e.raster.fixTop)
    }

    @Test fun envelopesReplaceByKeyJobAndBase() {
        val s = session()
        assertEquals(1, s.add(listOf(env("basis", 10, key = "heute-1"))))
        assertEquals(0, s.add(listOf(env("basis", 10, key = "heute-1")))) // gleiche id
        s.add(listOf(env("basis", 11, key = "heute-2"))) // neue Basis ersetzt
        assertEquals(listOf(11L), s.envelopes.map { it.id })
        s.add(listOf(env("fenster", 20, key = "eingang-a", job = "a")))
        s.add(listOf(env("fenster", 21, key = "antwort-x", job = "a"))) // gleicher job ersetzt
        assertEquals(listOf(11L, 21L), s.envelopes.map { it.id })
        assertEquals(21L, s.current?.id) // Fenster liegt über der Basis
        assertEquals(21L, s.since)
    }

    @Test fun bestandAndRemoved() {
        val s = session()
        s.add(listOf(env("basis", 10), env("fenster", 20, key = "f1"), env("fenster", 21, key = "f2")))
        s.applyBestand(null) // altes Format: nichts tun
        assertEquals(3, s.envelopes.size)
        s.applyBestand(setOf(10L, 21L))
        assertEquals(listOf(10L, 21L), s.envelopes.map { it.id })
        s.remove(null, "f2")
        assertEquals(10L, s.current?.id)
    }

    @Test fun checkSendsActionAndMarksPending() {
        val s = session()
        s.add(listOf(env("basis", 10)))
        val i = s.handle(Command.Confirm)!!
        assertEquals("check", i.action)
        assertEquals("t1", i.item)
        assertEquals(10L, i.card)
        assertEquals("vorgemerkt", i.label)
        val p = s.view().basePending
        assertEquals(2, p.size)
        assertEquals(composer.let { TestAssets.tilemap.glyph("box-pending") }, p[0].id)
        s.handle(Command.Down)
        val j = s.handle(Command.Confirm)!!
        assertEquals("uncheck", j.action) // zweiter Eintrag ist erledigt
        assertEquals("t2", j.item)
    }

    @Test fun windowChooseAndClose() {
        val s = session()
        s.add(listOf(env("basis", 10), env("fenster", 20, key = "f1"), env("fenster", 21, key = "f2")))
        val choose = s.handle(Command.Confirm)!!
        assertEquals("choose", choose.action)
        assertEquals("ok", choose.value)
        assertEquals(21L, s.current?.id) // Fenster 20 lokal geschlossen, kein close nötig
        val back = s.handle(Command.Back)!!
        assertEquals("close", back.action)
        assertEquals(21L, back.card)
        assertTrue(back.once)
        assertEquals(10L, s.current?.id)
        assertNull(s.handle(Command.Back)) // Basis: B tut nichts
    }

    @Test fun closeTargetClosesWindow() {
        val s = session()
        s.add(listOf(env("basis", 10), env("fenster", 20)))
        s.handle(Command.Down)
        val c = s.handle(Command.Confirm)!!
        assertEquals("close", c.action)
        assertEquals(10L, s.current?.id)
    }

    @Test fun pagingOnLongRaster() {
        val s = session()
        s.add(listOf(env("lang", 30)))
        // 14 Zeilen, fix 1/1 → 6 bewegliche Zeilen je Seite, 2 Seiten
        assertEquals(2, composer.pageCount(s.current!!.raster, true))
        assertTrue(s.status().endsWith("S1/2"))
        repeat(6) { s.handle(Command.Down) }
        assertEquals(6, s.cursor.focus)
        assertEquals(1, s.cursor.scroll) // Fokus auf Zeile 7 → eine Zeile weiter
        s.handle(Command.Right)
        assertEquals(6, s.cursor.scroll) // letzte Seite (maxScroll)
        assertTrue(s.status().endsWith("S2/2"))
        s.handle(Command.Left)
        assertEquals(0, s.cursor.scroll)
        assertEquals(5, s.cursor.focus) // letztes sichtbares Ziel beim Zurückblättern
        // Aktivieren nur, wenn das Ziel sichtbar ist
        assertNotNull(s.handle(Command.Confirm))
    }

    @Test fun focusFollowsSameItemOnNewVersion() {
        val s = session()
        s.add(listOf(env("basis", 10, key = "heute")))
        s.handle(Command.Down); s.handle(Command.Down)
        assertEquals(2, s.cursor.focus)
        s.add(listOf(env("basis", 11, key = "heute")))
        assertEquals(2, s.cursor.focus)
    }

    @Test fun textModeReadsCharsBack() {
        val s = session()
        s.add(listOf(env("basis", 10)))
        val lines = composer.textLines(s.view())
        assertTrue(lines.toString(), lines.any { "Gerade dran: Testkarte" in it })
        assertTrue(lines.toString(), lines.any { it.startsWith("> ") && "Funkschlüssel" in it })
        assertTrue(lines.size <= 5)
    }
}
