package de.pocketconcierge.g1.audio

/**
 * Ordnet die LC3-Pakete der Brille (`0xF1 seq daten…`) und meldet Frames an den Decoder:
 * vorhandene Frames als Bytes, verlorene als null (→ Packet Loss Concealment in liblc3).
 * seq läuft 0–255 und springt dann auf 0. Doppelte Pakete werden verworfen.
 *
 * Annahme: Pakete kommen in Reihenfolge (BLE-Notify auf einer Verbindung); ein Rücksprung um
 * weniger als [DUPLICATE_WINDOW] gilt als Duplikat, sonst als Lücke über den Überlauf.
 */
class Lc3Stream(
    private val frameBytes: Int = FRAME_BYTES,
    private val onFrame: (ByteArray?) -> Unit,
) {
    private var lastSeq = -1
    private var framesPerPacket = 0

    var packets = 0
        private set
    var lostPackets = 0
        private set
    var duplicates = 0
        private set
    var frames = 0
        private set

    fun push(seq: Int, data: ByteArray) {
        val s = seq and 0xff
        if (lastSeq >= 0) {
            val gap = (s - lastSeq + 256) % 256
            if (gap == 0 || gap > 256 - DUPLICATE_WINDOW) { duplicates++; return }
            val missing = gap - 1
            if (missing > 0) {
                lostPackets += missing
                val per = if (framesPerPacket > 0) framesPerPacket else maxOf(1, data.size / frameBytes)
                repeat(missing * per) { onFrame(null); frames++ }
            }
        }
        lastSeq = s
        packets++
        val n = data.size / frameBytes
        if (n > 0) framesPerPacket = n
        for (i in 0 until n) {
            onFrame(data.copyOfRange(i * frameBytes, (i + 1) * frameBytes))
            frames++
        }
    }

    companion object {
        const val FRAME_BYTES = 20
        const val SAMPLE_RATE = 16000
        const val FRAME_US = 10000
        const val SAMPLES_PER_FRAME = 160
        const val DUPLICATE_WINDOW = 16
    }
}

/** JNI-Schnittstelle zu liblc3 (app/src/main/cpp/lc3_jni.c). */
object Lc3Native {
    init { System.loadLibrary("g1lc3") }

    @JvmStatic external fun create(dtUs: Int, srHz: Int): Long
    @JvmStatic external fun samplesPerFrame(handle: Long): Int
    @JvmStatic external fun decode(handle: Long, frame: ByteArray?, out: ShortArray): Int
    @JvmStatic external fun free(handle: Long)
}

/** Ein LC3-Decoder je Aufnahme. Liefert PCM s16 mono 16 kHz. */
class Lc3Decoder : AutoCloseable {
    private var handle = Lc3Native.create(Lc3Stream.FRAME_US, Lc3Stream.SAMPLE_RATE)
    private val pcm = ShortArray(Lc3Stream.SAMPLES_PER_FRAME)

    init { check(handle != 0L) { "LC3-Decoder nicht erzeugt" } }

    /** frame == null: verlorener Frame, wird per PLC gefüllt. */
    fun decode(frame: ByteArray?): ShortArray {
        val r = Lc3Native.decode(handle, frame, pcm)
        check(r >= 0) { "LC3-Dekodierung fehlgeschlagen ($r)" }
        return pcm
    }

    override fun close() {
        if (handle != 0L) Lc3Native.free(handle)
        handle = 0
    }
}
