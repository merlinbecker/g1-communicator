package de.pocketconcierge.g1

import de.pocketconcierge.g1.render.Bitmap1
import de.pocketconcierge.g1.render.CardRenderer
import de.pocketconcierge.g1.render.RenderAssets
import de.pocketconcierge.g1.tiles.TileComposer
import de.pocketconcierge.g1.tiles.Tilemap
import java.io.File

/** Gemeinsame Testhilfen: Assets aus vendor/ (Pfade per Systemproperty aus app/build.gradle.kts). */
object TestAssets {
    val assetsDir = File(System.getProperty("g1.assets") ?: "../vendor/pocket-concierge-assets")
    val goldenDir = File(System.getProperty("g1.golden") ?: "src/test/resources/golden")
    val demoDir = File(System.getProperty("g1.demoBmp") ?: "src/test/resources/demo")
    val update = System.getProperty("g1.updateGolden") == "true"

    val assets: RenderAssets by lazy { RenderAssets.load { File(assetsDir, it).readBytes() } }
    val renderer by lazy { CardRenderer(assets) }

    /** Tilemap pocket aus vendor/ und Testraster aus tools/assets/tile_goldens.py (src/test/resources/tiles). */
    val tilemap: Tilemap by lazy { Tilemap.load { File(assetsDir, it).readBytes() } }
    val composer by lazy { TileComposer(tilemap) }
    val tilesDir: File get() = File(goldenDir.parentFile, "tiles")

    /** PBM (P4): Standardformat für 1-Bit-Bilder, mit jedem Bildbetrachter zu öffnen. */
    fun toPbm(b: Bitmap1): ByteArray {
        val rowBytes = (b.width + 7) / 8
        val head = "P4\n${b.width} ${b.height}\n".toByteArray()
        val data = ByteArray(rowBytes * b.height)
        for (y in 0 until b.height) for (x in 0 until b.width) {
            if (b[x, y]) data[y * rowBytes + x / 8] = (data[y * rowBytes + x / 8].toInt() or (0x80 ushr (x % 8))).toByte()
        }
        return head + data
    }
}
