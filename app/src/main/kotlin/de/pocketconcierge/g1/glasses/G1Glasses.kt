package de.pocketconcierge.g1.glasses

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class GlassesStatus(
    val left: G1Link.State = G1Link.State.DISCONNECTED,
    val right: G1Link.State = G1Link.State.DISCONNECTED,
    val name: String? = null,
    val lastTransferMs: Long? = null,
    val lastTransferOk: Boolean? = null,
    val lastTransferAt: Long? = null,
    val textMode: Boolean = false,
) {
    val ready get() = left == G1Link.State.READY && right == G1Link.State.READY
}

/** Gefundenes Brillenpaar beim Suchen. */
data class FoundPair(val channel: String, val left: String?, val right: String?, val leftName: String?, val rightName: String?) {
    val complete get() = left != null && right != null
}

/**
 * Beide Bügel der G1: Suchen, Verbinden, Herzschlag, Bild- und Textübertragung, Mikrofon, Ereignisse.
 * Abläufe nach der Demo (BmpUpdateManager, Proto), Zeiten dort übernommen und im Spike zu prüfen.
 */
@SuppressLint("MissingPermission")
class G1Glasses(private val context: Context, private val scope: CoroutineScope) {
    private val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter

    private var left: G1Link? = null
    private var right: G1Link? = null
    private val sendLock = Mutex()
    private var heartbeatJob: Job? = null
    private var watchJobs = mutableListOf<Job>()
    private var textSeq = 0

    private val _status = MutableStateFlow(GlassesStatus())
    val status: StateFlow<GlassesStatus> = _status

    private val _events = MutableSharedFlow<G1Protocol.Event>(extraBufferCapacity = 512)
    /** Ereignisse beider Bügel (TouchBar, Audio). */
    val events: SharedFlow<G1Protocol.Event> = _events

    private val _found = MutableStateFlow<List<FoundPair>>(emptyList())
    val found: StateFlow<List<FoundPair>> = _found
    private var scanning: ScanCallback? = null

    // ------------------------------------------------------------ Suchen

    fun startScan() {
        stopScan()
        _found.value = emptyList()
        val scanner = adapter?.bluetoothLeScanner ?: return
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val name = result.scanRecord?.deviceName ?: result.device.name
                val g = G1Protocol.parseName(name) ?: return
                val addr = result.device.address
                val list = _found.value.toMutableList()
                val i = list.indexOfFirst { it.channel == g.channel }
                val old = list.getOrNull(i) ?: FoundPair(g.channel, null, null, null, null)
                val next = if (g.side == G1Protocol.Side.LEFT) old.copy(left = addr, leftName = name) else old.copy(right = addr, rightName = name)
                if (i >= 0) list[i] = next else list += next
                _found.value = list
            }
        }
        scanning = cb
        scanner.startScan(null, ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), cb)
        scope.launch { delay(15_000); stopScan() }
    }

    fun stopScan() {
        scanning?.let { adapter?.bluetoothLeScanner?.stopScan(it) }
        scanning = null
    }

    // ------------------------------------------------------------ Verbinden

    fun connect(leftAddress: String, rightAddress: String, name: String?) {
        disconnect()
        val a = adapter ?: return
        val l = G1Link(context, G1Protocol.Side.LEFT, a.getRemoteDevice(leftAddress))
        val r = G1Link(context, G1Protocol.Side.RIGHT, a.getRemoteDevice(rightAddress))
        left = l; right = r
        _status.value = GlassesStatus(name = name)
        watchJobs += scope.launch {
            combine(l.state, r.state) { ls, rs -> ls to rs }.collect { (ls, rs) ->
                _status.value = _status.value.copy(left = ls, right = rs)
            }
        }
        for (link in listOf(l, r)) {
            watchJobs += scope.launch { link.incoming.collect { b -> G1Protocol.parseIncoming(link.side, b)?.let { _events.emit(it) } } }
            watchJobs += scope.launch { keepConnected(link) }
        }
        l.connect(); r.connect()
        heartbeatJob = scope.launch { heartbeat() }
    }

    /** Nach einem Abbruch mit Backoff neu verbinden; nach dem Verbinden Initialbefehl wie die Demo. */
    private suspend fun keepConnected(link: G1Link) {
        var backoff = 1000L
        link.state.collect { s ->
            when (s) {
                G1Link.State.READY -> {
                    backoff = 1000L
                    link.write(G1Protocol.init())
                }
                G1Link.State.DISCONNECTED -> if (link.wantsConnection) {
                    delay(backoff)
                    backoff = (backoff * 2).coerceAtMost(30_000)
                    if (link.wantsConnection && link.state.value == G1Link.State.DISCONNECTED) link.connect()
                }
                G1Link.State.CONNECTING -> Unit
            }
        }
    }

    fun disconnect() {
        heartbeatJob?.cancel()
        watchJobs.forEach { it.cancel() }
        watchJobs.clear()
        left?.disconnect(); right?.disconnect()
        left = null; right = null
        _status.value = GlassesStatus()
    }

    private suspend fun heartbeat() {
        var n = 0
        while (scope.isActive) {
            delay(HEARTBEAT_MS)
            if (!_status.value.ready) continue
            val data = G1Protocol.heartbeat(n++)
            sendLock.withLock {
                val l = left?.request(data, 1500) { it.isNotEmpty() && (it[0].toInt() and 0xff) == G1Protocol.CMD_HEARTBEAT }
                if (l != null) right?.request(data, 1500) { it.isNotEmpty() && (it[0].toInt() and 0xff) == G1Protocol.CMD_HEARTBEAT }
                else Log.w(TAG, "Herzschlag links ohne Antwort")
            }
        }
    }

    // ------------------------------------------------------------ Anzeige

    /** Überträgt ein BMP an beide Bügel (parallel, wie die Demo). Rückgabe: Erfolg. Dauer in [status]. */
    suspend fun sendBmp(bmp: ByteArray): Boolean = sendLock.withLock {
        val l = left ?: return false
        val r = right ?: return false
        val t0 = SystemClock.elapsedRealtime()
        val ok = kotlinx.coroutines.coroutineScope {
            val a = async { sendBmpTo(l, bmp) }
            val b = async { sendBmpTo(r, bmp) }
            a.await() and b.await()
        }
        val ms = SystemClock.elapsedRealtime() - t0
        Log.i(TAG, "BMP ${bmp.size} Byte in $ms ms, ok=$ok")
        _status.value = _status.value.copy(lastTransferMs = ms, lastTransferOk = ok, lastTransferAt = System.currentTimeMillis(), textMode = false)
        ok
    }

    private suspend fun sendBmpTo(link: G1Link, bmp: ByteArray): Boolean {
        for (p in G1Protocol.bmpPackets(bmp)) {
            if (!link.write(p)) return false
            delay(BMP_PACKET_DELAY_MS)
        }
        var end: ByteArray? = null
        for (i in 0 until 10) { // Demo: bis zu 10 Versuche, je 3 s
            end = link.request(G1Protocol.bmpEnd(), 3000)
            if (end != null) break
        }
        if (end == null || !G1Protocol.isBmpEndOk(end)) return false
        val crc = link.request(G1Protocol.crcCommand(bmp), 3000) ?: return false
        return G1Protocol.isCrcOk(crc)
    }

    /** Textmodus (Rückfall, 0x4E): erst links, nach Antwort rechts. */
    suspend fun sendText(text: String): Boolean = sendLock.withLock {
        val packets = G1Protocol.textPackets(text, textSeq++)
        val t0 = SystemClock.elapsedRealtime()
        var ok = true
        for (link in listOfNotNull(left, right)) {
            for (p in packets) {
                val resp = link.request(p, 2000)
                if (resp == null) { ok = false; break }
            }
            if (!ok) break
        }
        _status.value = _status.value.copy(
            lastTransferMs = SystemClock.elapsedRealtime() - t0, lastTransferOk = ok,
            lastTransferAt = System.currentTimeMillis(), textMode = true,
        )
        ok
    }

    /** Anzeige verlassen (Ruhemodus), Befehl 0x18 an beide Seiten. */
    suspend fun exit(): Boolean = sendLock.withLock {
        val l = left?.request(G1Protocol.exit(), 1500) != null
        val r = right?.request(G1Protocol.exit(), 1500) != null
        l && r
    }

    /** Mikrofon rechts an bzw. aus. Antwort 0E C9 = Erfolg. */
    suspend fun mic(on: Boolean): Boolean {
        val r = right?.request(G1Protocol.micOn(on), 1500) ?: return false
        return r.size > 1 && (r[1].toInt() and 0xff) == G1Protocol.RESP_OK
    }

    /** Winkel für „Kopf gehoben“ setzen (rechts). Antwort 0B C9 = Erfolg. */
    suspend fun headUpAngle(degrees: Int): Boolean = sendLock.withLock {
        val r = right?.request(G1Protocol.headUpAngle(degrees), 1500) { it.isNotEmpty() && (it[0].toInt() and 0xff) == G1Protocol.CMD_HEAD_UP_ANGLE }
        r != null && G1Protocol.isHeadUpAngleOk(r)
    }

    companion object {
        private const val TAG = "G1Glasses"
        const val HEARTBEAT_MS = 8000L
        const val BMP_PACKET_DELAY_MS = 5L
    }
}
