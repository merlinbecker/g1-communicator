package de.pocketconcierge.g1.audio

import de.pocketconcierge.g1.net.ApiClient
import de.pocketconcierge.g1.net.ApiException
import java.io.File
import java.io.FileOutputStream
import java.security.SecureRandom

/**
 * Aufnahmen als rohes PCM (s16le, mono, 16 kHz) im App-Speicher, bis der Server `done` mit 200 quittiert.
 * Dateien: `<id>.pcm` während der Aufnahme, nach dem Ende umbenannt in `<id>.ready`.
 */
class RecordingStore(private val dir: File) {
    init { dir.mkdirs() }

    class Writer internal constructor(val id: String, private val file: File) : AutoCloseable {
        private val out = FileOutputStream(file)
        private val buf = ByteArray(Lc3Stream.SAMPLES_PER_FRAME * 2)
        var bytes = 0L
            private set

        val seconds: Double get() = bytes / (2.0 * Lc3Stream.SAMPLE_RATE)

        fun write(pcm: ShortArray, count: Int = pcm.size) {
            var off = 0
            while (off < count) {
                val n = minOf(count - off, buf.size / 2)
                for (i in 0 until n) {
                    val v = pcm[off + i].toInt()
                    buf[i * 2] = v.toByte()
                    buf[i * 2 + 1] = (v shr 8).toByte()
                }
                out.write(buf, 0, n * 2)
                bytes += n * 2
                off += n
            }
        }

        override fun close() = out.close()
    }

    fun start(id: String = newId()): Writer = Writer(id, File(dir, "$id.pcm"))

    /** Aufnahme abschließen: bereit zum Hochladen. */
    fun finish(w: Writer) {
        w.close()
        File(dir, "${w.id}.pcm").renameTo(File(dir, "${w.id}.ready"))
    }

    fun discard(w: Writer) {
        w.close()
        File(dir, "${w.id}.pcm").delete()
    }

    fun pending(): List<String> =
        dir.listFiles { f -> f.name.endsWith(".ready") }.orEmpty().sortedBy { it.lastModified() }.map { it.name.removeSuffix(".ready") }

    fun data(id: String): ByteArray = File(dir, "$id.ready").readBytes()

    fun delete(id: String) {
        File(dir, "$id.ready").delete()
    }

    /** Reste abgebrochener Aufnahmen (App beendet während der Aufnahme) übernehmen. */
    fun recoverPartial() {
        dir.listFiles { f -> f.name.endsWith(".pcm") }.orEmpty().forEach { f ->
            if (f.length() >= MIN_BYTES) f.renameTo(File(dir, f.name.removeSuffix(".pcm") + ".ready")) else f.delete()
        }
    }

    companion object {
        /** 0,5 s: kürzere Aufnahmen gelten als versehentlich. */
        const val MIN_BYTES = Lc3Stream.SAMPLE_RATE // 0,5 s × 16000 × 2 Byte
        /** 30 s Grenze der Brille. */
        const val MAX_SECONDS = 30
        const val WARN_SECONDS = 25
        const val CHUNK = 64000 // ≤ 64 KB, ganze Samples
        private val random = SecureRandom()

        /** ID passend zu [A-Za-z0-9_-]{1,40} des Servers. */
        fun newId(prefix: String = "g1-"): String {
            val b = ByteArray(6)
            random.nextBytes(b)
            return prefix + b.joinToString("") { "%02x".format(it) }
        }

        fun chunks(size: Int): Int = maxOf(1, (size + CHUNK - 1) / CHUNK)
    }
}

/** Lädt eine Aufnahme hoch, setzt nach Abbruch fort (GET /rec/{id}) und schließt mit done ab. */
class RecordingUploader(private val api: ApiClient) {

    /** Lädt fehlende Stücke hoch und meldet done. Wirft bei Fehlern; erneuter Aufruf setzt fort. */
    suspend fun upload(id: String, data: ByteArray, onProgress: (Int, Int) -> Unit = { _, _ -> }) {
        val total = RecordingStore.chunks(data.size)
        val have = try {
            api.recStatus(id).have.toSet()
        } catch (e: ApiException) {
            if (e.status == 404) emptySet() else throw e
        }
        for (n in 0 until total) {
            if (n in have) continue
            val from = n * RecordingStore.CHUNK
            api.putChunk(id, n, data.copyOfRange(from, minOf(from + RecordingStore.CHUNK, data.size)))
            onProgress(n + 1, total)
        }
        try {
            api.recDone(id, total)
        } catch (e: ApiException) {
            if (e.status != 409) throw e
            // Server hat andere Stückzahl: Stand neu holen und fehlende nachsenden
            val again = api.recStatus(id).have.toSet()
            for (n in 0 until total) {
                if (n in again) continue
                val from = n * RecordingStore.CHUNK
                api.putChunk(id, n, data.copyOfRange(from, minOf(from + RecordingStore.CHUNK, data.size)))
            }
            api.recDone(id, total)
        }
    }
}
