package de.pocketconcierge.g1.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Rückfall: Handy- bzw. Headset-Mikrofon, gleiches Format wie die Brille (PCM s16le, mono, 16 kHz). */
class PhoneMic(private val scope: CoroutineScope) {
    private var record: AudioRecord? = null
    private var job: Job? = null

    /** Startet die Aufnahme; onPcm läuft auf einem IO-Thread. RECORD_AUDIO muss erteilt sein. */
    @SuppressLint("MissingPermission")
    fun start(onPcm: (ShortArray, Int) -> Unit): Boolean {
        stop()
        val min = AudioRecord.getMinBufferSize(Lc3Stream.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (min <= 0) return false
        val r = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, Lc3Stream.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 6400),
            )
        } catch (e: Exception) {
            return false
        }
        if (r.state != AudioRecord.STATE_INITIALIZED) { r.release(); return false }
        record = r
        r.startRecording()
        job = scope.launch(Dispatchers.IO) {
            val buf = ShortArray(Lc3Stream.SAMPLES_PER_FRAME * 10)
            try {
                while (isActive && r.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val n = r.read(buf, 0, buf.size)
                    if (n < 0) break
                    if (n > 0) onPcm(buf, n)
                }
            } finally {
                r.release() // erst hier freigeben, damit kein read() auf ein freigegebenes Objekt läuft
            }
        }
        return true
    }

    fun stop() {
        record?.let { try { it.stop() } catch (_: Exception) {} }
        job?.cancel()
        job = null
        record = null
    }
}
