package de.pocketconcierge.g1.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class Lc3StreamTest {
    private val frames = mutableListOf<ByteArray?>()
    private val s = Lc3Stream { frames += it }
    private fun pkt(fill: Int) = ByteArray(200) { fill.toByte() }

    @Test fun tenFramesPerPacket() {
        s.push(0, pkt(1))
        assertEquals(10, frames.size)
        assertEquals(20, frames[0]!!.size)
    }

    @Test fun gapBecomesPlcFrames() {
        s.push(0, pkt(1)); s.push(3, pkt(2))
        assertEquals(2, s.lostPackets)
        assertEquals(40, frames.size)
        assertEquals(20, frames.count { it == null })
    }

    @Test fun wrapAroundIsNoGap() {
        s.push(254, pkt(1)); s.push(255, pkt(1)); s.push(0, pkt(1)); s.push(1, pkt(1))
        assertEquals(0, s.lostPackets)
        assertEquals(40, frames.size)
    }

    @Test fun duplicatesDropped() {
        s.push(5, pkt(1)); s.push(5, pkt(1)); s.push(4, pkt(1)); s.push(6, pkt(1))
        assertEquals(2, s.duplicates)
        assertEquals(20, frames.size)
        assertEquals(0, s.lostPackets)
    }
}
