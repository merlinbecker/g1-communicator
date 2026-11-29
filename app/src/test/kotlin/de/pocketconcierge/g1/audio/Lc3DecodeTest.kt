package de.pocketconcierge.g1.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.sqrt

/**
 * Echte LC3-Dekodierung über die JNI-Brücke (für den Rechner gebaut, Gradle-Task hostLc3).
 * Testdatei: 440-Hz-Sinus, 16 kHz, 10 ms, 20 Byte je Frame (wie die Brille), mit liblc3 kodiert.
 */
class Lc3DecodeTest {
    private val frames: List<ByteArray> = File(System.getProperty("g1.lc3Vector")).readBytes().toList()
        .chunked(Lc3Stream.FRAME_BYTES).map { it.toByteArray() }

    private fun decodeAll(drop: Set<Int> = emptySet()): ShortArray {
        val out = ArrayList<Short>()
        Lc3Decoder().use { d ->
            frames.forEachIndexed { i, f -> out += d.decode(if (i in drop) null else f).toList() }
        }
        return out.toShortArray()
    }

    private fun rms(s: ShortArray, from: Int, to: Int) =
        sqrt((from until to).sumOf { s[it].toDouble() * s[it] } / (to - from))

    @Test fun decodesSineAt440Hz() {
        val pcm = decodeAll()
        assertEquals(frames.size * Lc3Stream.SAMPLES_PER_FRAME, pcm.size)
        // Einschwingen überspringen, dann Nulldurchgänge zählen: 440 Hz → ~880 je Sekunde
        val from = 1600
        var crossings = 0
        for (i in from + 1 until pcm.size) if ((pcm[i - 1] < 0) != (pcm[i] < 0)) crossings++
        val hz = crossings / 2.0 / ((pcm.size - from) / 16000.0)
        assertTrue("Frequenz $hz", hz in 420.0..460.0)
        assertTrue("zu leise", rms(pcm, from, pcm.size) > 1000)
    }

    @Test fun lostFramesAreConcealed() {
        val pcm = decodeAll(drop = setOf(50, 51))
        val gap = rms(pcm, 50 * 160, 52 * 160)
        assertTrue("PLC liefert Signal statt Stille ($gap)", gap > 300)
    }

    @Test fun streamFeedsDecoderWithGaps() {
        val got = ArrayList<ByteArray?>()
        val s = Lc3Stream { got += it }
        // 10 Frames je Paket wie die Brille, Paket 2 fehlt
        val packets = frames.take(40).chunked(10).map { it.reduce { a, b -> a + b } }
        s.push(0, packets[0]); s.push(1, packets[1]); s.push(3, packets[3])
        assertEquals(40, got.size)
        assertEquals(10, got.count { it == null })
        Lc3Decoder().use { d -> got.forEach { d.decode(it) } }
    }
}
