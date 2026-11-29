package de.pocketconcierge.g1.glasses

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Eine BLE-Verbindung zu einem Bügel der G1 (Nordic UART). Aufbau wie BleManager.kt der Demo
 * (EvenDemoApp, BSD-2-Clause): Dienste suchen, Notify einschalten, MTU 251, Schreiben ohne Antwort.
 * Zusätzlich: Schreibvorgänge serialisiert (Warten auf onCharacteristicWrite) und Anfrage/Antwort
 * über das erste Byte.
 */
@SuppressLint("MissingPermission") // Berechtigungen prüft der Dienst vor dem Verbinden
class G1Link(
    private val context: Context,
    val side: G1Protocol.Side,
    val device: BluetoothDevice,
) {
    enum class State { DISCONNECTED, CONNECTING, READY }

    private val _state = MutableStateFlow(State.DISCONNECTED)
    val state: StateFlow<State> = _state

    private val _incoming = MutableSharedFlow<ByteArray>(extraBufferCapacity = 256, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val incoming: SharedFlow<ByteArray> = _incoming

    private var gatt: BluetoothGatt? = null
    private var tx: BluetoothGattCharacteristic? = null
    private val writeLock = Mutex()
    @Volatile private var writeDone: CompletableDeferred<Boolean>? = null
    private val waiters = CopyOnWriteArrayList<Pair<(ByteArray) -> Boolean, CompletableDeferred<ByteArray>>>()
    @Volatile private var wanted = false
    var mtu = 23
        private set

    fun connect() {
        wanted = true
        if (gatt != null) return
        _state.value = State.CONNECTING
        gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
    }

    fun disconnect() {
        wanted = false
        gatt?.disconnect()
        gatt?.close()
        gatt = null
        tx = null
        _state.value = State.DISCONNECTED
        writeDone?.complete(false)
    }

    /** Schreibt ohne Antwort; wartet, bis der Stack den Puffer angenommen hat. */
    suspend fun write(data: ByteArray): Boolean = writeLock.withLock {
        val g = gatt ?: return false
        val c = tx ?: return false
        val done = CompletableDeferred<Boolean>()
        writeDone = done
        val started = if (Build.VERSION.SDK_INT >= 33) {
            g.writeCharacteristic(c, data, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) == BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            run {
                c.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                c.value = data
                g.writeCharacteristic(c)
            }
        }
        if (!started) return false
        withTimeoutOrNull(WRITE_TIMEOUT_MS) { done.await() } ?: true
    }

    /** Sendet und wartet auf die erste passende Antwort (Standard: gleiches erstes Byte). */
    suspend fun request(
        data: ByteArray,
        timeoutMs: Long = 2000,
        match: (ByteArray) -> Boolean = { G1Protocol.matches(data, it) },
    ): ByteArray? {
        val d = CompletableDeferred<ByteArray>()
        val entry = match to d
        waiters += entry
        try {
            if (!write(data)) return null
            return withTimeoutOrNull(timeoutMs) { d.await() }
        } finally {
            waiters -= entry
        }
    }

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                Log.i(TAG, "$side verbunden, suche Dienste")
                g.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                Log.i(TAG, "$side getrennt (status $status)")
                tx = null
                writeDone?.complete(false)
                _state.value = State.DISCONNECTED
                g.close()
                if (gatt === g) gatt = null
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) { g.disconnect(); return }
            val service = g.getService(UUID.fromString(G1Protocol.SERVICE_UUID)) ?: run { g.disconnect(); return }
            val rx = service.getCharacteristic(UUID.fromString(G1Protocol.NOTIFY_UUID)) ?: run { g.disconnect(); return }
            tx = service.getCharacteristic(UUID.fromString(G1Protocol.WRITE_UUID)) ?: run { g.disconnect(); return }
            g.setCharacteristicNotification(rx, true)
            val ccc = rx.getDescriptor(UUID.fromString(G1Protocol.CCC_DESCRIPTOR))
            if (ccc != null) {
                if (Build.VERSION.SDK_INT >= 33) {
                    g.writeDescriptor(ccc, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                } else {
                    @Suppress("DEPRECATION")
                    run { ccc.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE; g.writeDescriptor(ccc) }
                }
            } else {
                g.requestMtu(G1Protocol.MTU)
            }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            g.requestMtu(G1Protocol.MTU)
        }

        override fun onMtuChanged(g: BluetoothGatt, newMtu: Int, status: Int) {
            mtu = newMtu
            Log.i(TAG, "$side MTU $newMtu")
            g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
            if (device.bondState == BluetoothDevice.BOND_NONE) device.createBond()
            _state.value = State.READY
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            writeDone?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            deliver(value)
        }

        @Deprecated("Android < 13")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < 33) deliver(c.value ?: return)
        }
    }

    private fun deliver(value: ByteArray) {
        val copy = value.copyOf()
        for ((match, d) in waiters) {
            if (!d.isCompleted && match(copy)) { d.complete(copy); return }
        }
        _incoming.tryEmit(copy)
    }

    val wantsConnection: Boolean get() = wanted

    companion object {
        private const val TAG = "G1Link"
        private const val WRITE_TIMEOUT_MS = 1000L
    }
}
