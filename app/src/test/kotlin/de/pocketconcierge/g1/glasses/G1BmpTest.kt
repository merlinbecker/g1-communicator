package de.pocketconcierge.g1.glasses

import de.pocketconcierge.g1.TestAssets
import de.pocketconcierge.g1.render.Bitmap1
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class G1BmpTest {
    private val demo = File(TestAssets.demoDir, "image_2.bmp").readBytes()

    @Test fun headerMatchesDemoImage() {
        val ours = G1Bmp.encode(Bitmap1(576, 136))
        assertEquals(demo.size, ours.size)
        assertEquals(G1Bmp.FILE_SIZE, ours.size)
        // Kopf und Palette byte-genau wie das Beispielbild der Even-Demo
        assertArrayEquals(demo.copyOfRange(0, G1Bmp.HEADER_SIZE), ours.copyOfRange(0, G1Bmp.HEADER_SIZE))
    }

    @Test fun roundTripPixelsBottomUp() {
        val b = Bitmap1(576, 136)
        b.pixels[0] = true // links oben leuchtet
        b.pixels[135 * 576 + 575] = true // rechts unten
        val out = G1Bmp.encode(b)
        // Zeilen von unten: links oben steht in der letzten Zeile, leuchtend = Bit 0
        val topRow = G1Bmp.HEADER_SIZE + 135 * G1Bmp.ROW_BYTES
        assertEquals(0x7f, out[topRow].toInt() and 0xff)
        assertEquals(0xfe, out[G1Bmp.HEADER_SIZE + G1Bmp.ROW_BYTES - 1].toInt() and 0xff)
        assertEquals(0xff, out[G1Bmp.HEADER_SIZE + 1].toInt() and 0xff)
    }

    @Test fun invertedPolarityOption() {
        val out = G1Bmp.encode(Bitmap1(576, 136), inkIsLit = false)
        assertEquals(0x00, out[G1Bmp.HEADER_SIZE].toInt() and 0xff)
    }
}
