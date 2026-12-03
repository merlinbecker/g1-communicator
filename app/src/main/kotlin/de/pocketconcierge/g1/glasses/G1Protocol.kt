package de.pocketconcierge.g1.glasses

import java.util.zip.CRC32

/**
 * Befehle und Pakete der Even Realities G1, nach der Demo-App (EvenDemoApp, BSD-2-Clause,
 * lib/services/proto.dart, lib/controllers/bmp_update_manager.dart, lib/services/evenai_proto.dart).
 * Reine Funktionen ohne Bluetooth, damit sie auf der JVM testbar sind.
 */
object G1Protocol {
    const val SERVICE_UUID = "6E400001-B5A3-F393-E0A9-E50E24DCCA9E"
    const val WRITE_UUID = "6E400002-B5A3-F393-E0A9-E50E24DCCA9E"
    const val NOTIFY_UUID = "6E400003-B5A3-F393-E0A9-E50E24DCCA9E"
    const val CCC_DESCRIPTOR = "00002902-0000-1000-8000-00805f9b34fb"
    const val MTU = 251

    const val CMD_BMP = 0x15
    const val CMD_CRC = 0x16
    const val CMD_EXIT = 0x18
    const val CMD_BMP_END = 0x20
    const val CMD_HEARTBEAT = 0x25
    const val CMD_MIC = 0x0E
    const val CMD_TEXT = 0x4E
    const val CMD_AUDIO = 0xF1
    const val CMD_EVENT = 0xF5
    const val CMD_INIT = 0xF4
    /** Winkel für „Kopf gehoben“ (0–60°), nur an rechts (Quellen: research.md von Spec 002). */
    const val CMD_HEAD_UP_ANGLE = 0x0B
    const val HEAD_UP_ANGLE_MAX = 60
    const val RESP_OK = 0xC9
    const val RESP_FAIL = 0xCA

    const val BMP_PACKET = 194
    val BMP_ADDRESS = byteArrayOf(0x00, 0x1c, 0x00, 0x00)
    const val TEXT_PACKET = 191

    // Ereignisse der TouchBar (zweites Byte nach 0xF5)
    const val EVT_DOUBLE_TAP = 0x00
    const val EVT_SINGLE_TAP = 0x01
    /** Kopf gehoben bzw. gesenkt. Nicht in der Demo; Quellen: specs/002-tiles-kopf-controller/research.md. */
    const val EVT_HEAD_UP = 0x02
    const val EVT_HEAD_DOWN = 0x03
    const val EVT_SILENT_ON = 0x04
    const val EVT_SILENT_OFF = 0x05
    const val EVT_AI_START = 0x17
    const val EVT_AI_STOP = 0x18

    private val NAME = Regex("^G1_(\\d+)_([LR])_(.+)$")

    data class GlassName(val channel: String, val side: Side, val id: String)

    enum class Side { LEFT, RIGHT }

    fun parseName(name: String?): GlassName? {
        val m = NAME.find(name ?: return null) ?: return null
        return GlassName(m.groupValues[1], if (m.groupValues[2] == "L") Side.LEFT else Side.RIGHT, m.groupValues[3])
    }

    /** Herzschlag `[0x25, 6, 0, seq, 0x04, seq]`, seq wie in der Demo `% 0xff`. */
    fun heartbeat(counter: Int): ByteArray {
        val s = (counter % 0xff).toByte()
        return byteArrayOf(CMD_HEARTBEAT.toByte(), 6, 0, s, 0x04, s)
    }

    fun isHeartbeatOk(r: ByteArray) = r.size > 5 && (r[0].toInt() and 0xff) == CMD_HEARTBEAT && r[4].toInt() == 0x04

    fun micOn(on: Boolean) = byteArrayOf(CMD_MIC.toByte(), if (on) 1 else 0)

    fun exit() = byteArrayOf(CMD_EXIT.toByte())

    /** `[0x0B, winkel, 0x01]`, Winkel auf 0–60 begrenzt; drittes Byte fest 0x01 (wie MentraOS und even_glasses). */
    fun headUpAngle(degrees: Int) = byteArrayOf(CMD_HEAD_UP_ANGLE.toByte(), degrees.coerceIn(0, HEAD_UP_ANGLE_MAX).toByte(), 0x01)

    fun isHeadUpAngleOk(r: ByteArray) = r.size > 1 && (r[0].toInt() and 0xff) == CMD_HEAD_UP_ANGLE && (r[1].toInt() and 0xff) == RESP_OK

    fun init() = byteArrayOf(CMD_INIT.toByte(), 0x01)

    /** BMP-Pakete: je 194 Byte Daten, `[0x15, i, …]`, das erste zusätzlich mit Adresse `00 1c 00 00`. */
    fun bmpPackets(bmp: ByteArray): List<ByteArray> {
        val out = ArrayList<ByteArray>()
        var i = 0
        var off = 0
        while (off < bmp.size) {
            val end = minOf(off + BMP_PACKET, bmp.size)
            val head = if (i == 0) byteArrayOf(CMD_BMP.toByte(), 0) + BMP_ADDRESS else byteArrayOf(CMD_BMP.toByte(), (i and 0xff).toByte())
            out += head + bmp.copyOfRange(off, end)
            off = end
            i++
        }
        return out
    }

    fun bmpEnd() = byteArrayOf(CMD_BMP_END.toByte(), 0x0d, 0x0e)

    fun isBmpEndOk(r: ByteArray) = r.size > 1 && (r[0].toInt() and 0xff) == CMD_BMP_END && (r[1].toInt() and 0xff) == RESP_OK

    /** CRC-32/XZ (= java.util.zip.CRC32) über Adresse + Bilddaten, big endian. */
    fun crc(bmp: ByteArray): Long {
        val c = CRC32()
        c.update(BMP_ADDRESS)
        c.update(bmp)
        return c.value
    }

    fun crcCommand(bmp: ByteArray): ByteArray {
        val v = crc(bmp)
        return byteArrayOf(
            CMD_CRC.toByte(),
            (v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte(),
        )
    }

    fun isCrcOk(r: ByteArray) = r.size > 5 && (r[0].toInt() and 0xff) == CMD_CRC && (r[5].toInt() and 0xff) == RESP_OK

    /**
     * Textpakete `0x4E` (Rückfall): `[0x4E, seq, maxSeq, i, newScreen, pos_hi, pos_lo, page, maxPage, utf8…]`,
     * höchstens 191 Byte Text je Paket. newScreen 0x71 = neuer Inhalt + „Text Show“.
     */
    fun textPackets(text: String, syncSeq: Int, page: Int = 1, maxPage: Int = 1, newScreen: Int = 0x71, pos: Int = 0): List<ByteArray> {
        val data = text.toByteArray(Charsets.UTF_8)
        val n = maxOf(1, (data.size + TEXT_PACKET - 1) / TEXT_PACKET)
        return (0 until n).map { i ->
            val chunk = data.copyOfRange(minOf(i * TEXT_PACKET, data.size), minOf((i + 1) * TEXT_PACKET, data.size))
            byteArrayOf(
                CMD_TEXT.toByte(), (syncSeq and 0xff).toByte(), n.toByte(), i.toByte(), newScreen.toByte(),
                (pos shr 8).toByte(), pos.toByte(), page.toByte(), maxPage.toByte(),
            ) + chunk
        }
    }

    /** Antwort passt zur Anfrage, wenn das erste Byte gleich ist (wie BleManager der Demo). */
    fun matches(request: ByteArray, response: ByteArray) = response.isNotEmpty() && request.isNotEmpty() && response[0] == request[0]

    /** Ereignisse der Brille, bereits nach Bügel unterschieden. */
    sealed interface Event {
        data class Tap(val side: Side) : Event
        data object DoubleTap : Event
        /** Kopf gehoben ([up] = true) bzw. gesenkt. */
        data class Head(val up: Boolean) : Event
        data object TalkStart : Event
        data object TalkStop : Event
        data class Silent(val on: Boolean) : Event
        data class Audio(val seq: Int, val data: ByteArray) : Event
        data class Other(val bytes: ByteArray) : Event
    }

    fun parseIncoming(side: Side, b: ByteArray): Event? {
        if (b.isEmpty()) return null
        return when (b[0].toInt() and 0xff) {
            CMD_AUDIO -> if (b.size >= 2) Event.Audio(b[1].toInt() and 0xff, b.copyOfRange(2, b.size)) else null
            CMD_EVENT -> when (if (b.size > 1) b[1].toInt() and 0xff else -1) {
                EVT_DOUBLE_TAP -> Event.DoubleTap
                EVT_SINGLE_TAP -> Event.Tap(side)
                EVT_HEAD_UP -> Event.Head(true)
                EVT_HEAD_DOWN -> Event.Head(false)
                EVT_SILENT_ON -> Event.Silent(true)
                EVT_SILENT_OFF -> Event.Silent(false)
                EVT_AI_START -> Event.TalkStart
                EVT_AI_STOP -> Event.TalkStop
                else -> Event.Other(b)
            }
            else -> Event.Other(b)
        }
    }
}
