package de.pocketconcierge.g1

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

class G1App : Application() {
    val communicator: Communicator by lazy { Communicator(this) }
}

/** Laufzeitberechtigungen je nach Android-Version. */
object PermissionState {
    fun bluetoothPermissions(): Array<String> = if (Build.VERSION.SDK_INT >= 31) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun all(): Array<String> {
        val list = bluetoothPermissions().toMutableList()
        list += Manifest.permission.RECORD_AUDIO
        if (Build.VERSION.SDK_INT >= 33) list += Manifest.permission.POST_NOTIFICATIONS
        return list.toTypedArray()
    }

    private fun granted(c: Context, p: String) = ContextCompat.checkSelfPermission(c, p) == PackageManager.PERMISSION_GRANTED

    fun hasBluetooth(c: Context) = bluetoothPermissions().all { granted(c, it) }

    fun hasMic(c: Context) = granted(c, Manifest.permission.RECORD_AUDIO)
}
