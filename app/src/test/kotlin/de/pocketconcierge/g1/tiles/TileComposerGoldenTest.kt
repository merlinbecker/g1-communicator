package de.pocketconcierge.g1.tiles

import de.pocketconcierge.g1.TestAssets
import de.pocketconcierge.g1.glasses.G1Bmp
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Zusammensetzen der Tiles (Spec 002, FR-005) gegen Referenzbilder, die tools/assets/tile_goldens.py unabhängig
 * in Python erzeugt (gleiche Testraster, gleiche Regeln). Byte-genau: PBM je Fall und das fertige BMP der Brille.
 */
class TileComposerGoldenTest {
    private val composer = TestAssets.composer
    private val dir = TestAssets.tilesDir

    private fun envelope(name: String): TileEnvelope =
        TileParser.envelope(File(dir, "$name.json").readText()) ?: error("Hülle $name unlesbar")

    private fun cells(e: Any?): List<PendingCell> = (e as? JsonArray).orEmpty().map { c ->
        val a = (c as JsonArray).map { (it as JsonPrimitive).intOrNull!! }
        PendingCell(a[0], a[1], a[2])
    }

    private fun view(c: JsonObject): TileView {
        fun str(k: String) = (c[k] as? JsonPrimitive)?.contentOrNull
        fun int(k: String) = (c[k] as? JsonPrimitive)?.intOrNull ?: 0
        return TileView(
            base = str("base")?.let { envelope(it).raster },
            window = str("window")?.let { envelope(it).raster },
            cursor = TileCursor(int("focus"), int("scroll")),
            baseScroll = int("baseScroll"),
            basePending = cells(c["basePending"]),
            windowPending = cells(c["windowPending"]),
            status = str("status"),
        )
    }

    private val cases: List<JsonObject> by lazy {
        (Json.parseToJsonElement(File(dir, "cases.json").readText()) as JsonArray).map { it as JsonObject }
    }

    @Test fun matchesPythonReference() {
        assertTrue(cases.size >= 5)
        for (c in cases) {
            val name = (c["name"] as JsonPrimitive).content
            val img = composer.compose(view(c))
            assertEquals(576, img.width)
            assertEquals(136, img.height)
            val golden = File(TestAssets.goldenDir, "tiles_$name.pbm").readBytes()
            assertArrayEquals("Fall $name weicht vom Referenzbild ab", golden, TestAssets.toPbm(img))
        }
    }

    /** Polarität (Kapitel 8): Tinte = leuchtet = Palettenindex 0 im BMP; Datei byte-gleich mit der Referenz. */
    @Test fun bmpGoldenBytes() {
        val img = composer.compose(view(cases.first { (it["name"] as JsonPrimitive).content == "basis" }))
        val bmp = G1Bmp.encode(img)
        assertArrayEquals(File(TestAssets.goldenDir, "tiles_basis_g1.bmp").readBytes(), bmp)
    }

    @Test fun marginsStayDark() {
        val img = composer.compose(view(cases.first { (it["name"] as JsonPrimitive).content == "basis" }))
        // Versatz (0, 4): die 4 Zeilen oben und unten sind Papier (dunkel), auch unter der invertierten Kopfzeile
        for (y in (0 until 4) + (132 until 136)) for (x in 0 until 576) assertFalse("($x, $y)", img[x, y])
        // Zeile 0 ist invertiert gefüllt: unterhalb des Rands leuchtet sie
        assertTrue(img[0, 4])
    }

    @Test fun emptyViewIsBlank() {
        val img = composer.compose(TileView(base = null))
        assertTrue(img.pixels.none { it })
    }
}
