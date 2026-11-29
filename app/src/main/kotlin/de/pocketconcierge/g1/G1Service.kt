package de.pocketconcierge.g1

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import de.pocketconcierge.g1.glasses.G1Link
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Foreground Service (Typ connectedDevice, während einer Handy-Aufnahme zusätzlich microphone).
 * Hält den Prozess und damit BLE, Serververbindung und Upload am Leben; zeigt den Zustand in der Statusleiste.
 * Controller-Eingaben kommen über die Activity (ADR-003).
 */
class G1Service : LifecycleService() {
    private var mic = false
    private var text = "Startet …"

    override fun onCreate() {
        super.onCreate()
        createChannel()
        promote()
        val c = (application as G1App).communicator
        c.start()
        lifecycleScope.launch {
            c.state.map { describe(it) }.distinctUntilChanged().collect { t ->
                text = t
                getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification())
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_MIC_ON -> { mic = true; promote() }
            ACTION_MIC_OFF -> { mic = false; promote() }
            ACTION_STOP -> { stopSelf(); return START_NOT_STICKY }
        }
        return START_STICKY
    }

    private fun promote() {
        var type = if (PermissionState.hasBluetooth(this)) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0
        if (mic && PermissionState.hasMic(this) && Build.VERSION.SDK_INT >= 30) {
            type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        if (type == 0) type = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type)
        } catch (e: Exception) {
            // z. B. fehlende Berechtigung für den Typ: ohne Mikrofon-Typ weiter
            if (mic) { mic = false; promote() } else stopSelf()
        }
    }

    private fun describe(s: UiState): String {
        val server = when (s.link) {
            Link.LIVE -> "Server verbunden"
            Link.CONNECTING -> "verbinde Server …"
            Link.OFFLINE -> "Server offline"
            Link.NOT_CONFIGURED -> "Server nicht eingerichtet"
        }
        val g = s.glasses
        val glasses = when {
            g.ready -> "Brille verbunden"
            g.left == G1Link.State.READY || g.right == G1Link.State.READY -> "Brille einseitig"
            else -> "Brille getrennt"
        }
        val rec = s.recording?.let { " · Aufnahme ${it.seconds} s" } ?: ""
        return "$server · $glasses$rec"
    }

    private fun notification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_g1)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun createChannel() {
        val ch = NotificationChannel(CHANNEL, getString(R.string.channel_status), NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    companion object {
        private const val CHANNEL = "status"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_MIC_ON = "de.pocketconcierge.g1.MIC_ON"
        private const val ACTION_MIC_OFF = "de.pocketconcierge.g1.MIC_OFF"
        private const val ACTION_STOP = "de.pocketconcierge.g1.STOP"

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, G1Service::class.java))
        }

        fun startMicrophone(context: Context, on: Boolean) {
            try {
                context.startService(Intent(context, G1Service::class.java).setAction(if (on) ACTION_MIC_ON else ACTION_MIC_OFF))
            } catch (e: Exception) {
                // Dienst nicht startbar (Hintergrund-Einschränkung): Aufnahme läuft trotzdem, solange die App vorn ist
            }
        }
    }
}
