package de.pocketconcierge.g1.glasses

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.zip.CRC32

class G1ProtocolTest {
    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test fun bmpPacketsLikeDemo() {
        val bmp = ByteArray(G1Bmp.FILE_SIZE) { it.toByte() }
        val p = G1Protocol.bmpPackets(bmp)
        assertEquals((G1Bmp.FILE_SIZE + 193) / 194, p.size) // 51 Pakete
        assertArrayEquals(bytes(0x15, 0, 0x00, 0x1c, 0x00, 0x00), p[0].copyOfRange(0, 6))
        assertEquals(6 + 194, p[0].size)
        assertArrayEquals(bytes(0x15, 1), p[1].copyOfRange(0, 2))
        assertEquals(bmp[194], p[1][2])
        assertEquals(2 + G1Bmp.FILE_SIZE - 50 * 194, p.last().size)
        val total = p.sumOf { it.size } - 6 - (p.size - 1) * 2
        assertEquals(G1Bmp.FILE_SIZE, total)
    }

    @Test fun crcOverAddressAndData() {
        val bmp = byteArrayOf(1, 2, 3)
        val ref = CRC32().apply { update(bytes(0x00, 0x1c, 0x00, 0x00) + bmp) }.value
        val cmd = G1Protocol.crcCommand(bmp)
        assertEquals(0x16, cmd[0].toInt())
        val v = ((cmd[1].toLong() and 0xff) shl 24) or ((cmd[2].toLong() and 0xff) shl 16) or
            ((cmd[3].toLong() and 0xff) shl 8) or (cmd[4].toLong() and 0xff)
        assertEquals(ref, v)
        assertTrue(G1Protocol.isCrcOk(bytes(0x16, 0, 0, 0, 0, 0xC9)))
    }

    @Test fun heartbeatAndEnd() {
        assertArrayEquals(bytes(0x25, 6, 0, 3, 4, 3), G1Protocol.heartbeat(3))
        assertArrayEquals(bytes(0x25, 6, 0, 0, 4, 0), G1Protocol.heartbeat(255))
        assertArrayEquals(bytes(0x20, 0x0d, 0x0e), G1Protocol.bmpEnd())
        assertTrue(G1Protocol.isBmpEndOk(bytes(0x20, 0xC9)))
    }

    @Test fun textPacketsSplitUtf8() {
        val p = G1Protocol.textPackets("ä".repeat(150), syncSeq = 2)
        assertEquals(2, p.size)
        assertArrayEquals(bytes(0x4E, 2, 2, 0, 0x71, 0, 0, 1, 1), p[0].copyOfRange(0, 9))
        assertEquals(9 + 191, p[0].size)
        assertEquals(1, p[1][3].toInt())
    }

    @Test fun parsesNamesAndEvents() {
        assertEquals(G1Protocol.GlassName("42", G1Protocol.Side.LEFT, "ABC"), G1Protocol.parseName("G1_42_L_ABC"))
        assertEquals(null, G1Protocol.parseName("Even G1"))
        val L = G1Protocol.Side.LEFT
        assertEquals(G1Protocol.Event.TalkStart, G1Protocol.parseIncoming(L, bytes(0xF5, 0x17)))
        assertEquals(G1Protocol.Event.TalkStop, G1Protocol.parseIncoming(L, bytes(0xF5, 0x18)))
        assertEquals(G1Protocol.Event.Tap(L), G1Protocol.parseIncoming(L, bytes(0xF5, 0x01)))
        assertEquals(G1Protocol.Event.DoubleTap, G1Protocol.parseIncoming(L, bytes(0xF5, 0x00)))
        val a = G1Protocol.parseIncoming(L, bytes(0xF1, 9, 1, 2, 3)) as G1Protocol.Event.Audio
        assertEquals(9, a.seq)
        assertArrayEquals(bytes(1, 2, 3), a.data)
    }

    /** Spec 002: Kopf heben/senken (Quellen in specs/002-tiles-kopf-controller/research.md) und Winkelbefehl. */
    @Test fun headEventsAndAngle() {
        val R = G1Protocol.Side.RIGHT
        assertEquals(G1Protocol.Event.Head(true), G1Protocol.parseIncoming(R, bytes(0xF5, 0x02)))
        assertEquals(G1Protocol.Event.Head(false), G1Protocol.parseIncoming(R, bytes(0xF5, 0x03)))
        assertEquals(G1Protocol.Event.Head(true), G1Protocol.parseIncoming(G1Protocol.Side.LEFT, bytes(0xF5, 0x02)))
        assertArrayEquals(bytes(0x0B, 30, 0x01), G1Protocol.headUpAngle(30))
        assertArrayEquals(bytes(0x0B, 60, 0x01), G1Protocol.headUpAngle(90))
        assertArrayEquals(bytes(0x0B, 0, 0x01), G1Protocol.headUpAngle(-5))
        assertTrue(G1Protocol.isHeadUpAngleOk(bytes(0x0B, 0xC9)))
        assertEquals(false, G1Protocol.isHeadUpAngleOk(bytes(0x0B, 0xCA)))
    }
}
