package de.pocketconcierge.g1

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import de.pocketconcierge.g1.input.Button
import de.pocketconcierge.g1.input.InputMachine
import de.pocketconcierge.g1.input.KeyMap
import de.pocketconcierge.g1.ui.AppScreen
import de.pocketconcierge.g1.ui.ControllerLog
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Einzige Activity. Empfängt die Gamepad-Ereignisse (ADR-003, Variante A): Sie kommen nur im Vordergrund an,
 * daher hält die Activity den Bildschirm an und darf über dem Sperrbildschirm laufen.
 */
class MainActivity : ComponentActivity() {
    private val communicator by lazy { (application as G1App).communicator }
    private val handler = Handler(Looper.getMainLooper())
    private var keyMap = KeyMap.DEFAULT
    val controllerLog = ControllerLog()

    private val input = InputMachine(emit = { cmd ->
        controllerLog.add("→ ${cmd.javaClass.simpleName}")
        communicator.command(cmd)
    })

    private val ticker = object : Runnable {
        override fun run() {
            input.tick(SystemClock.uptimeMillis())
            if (input.needsTick) handler.postDelayed(this, 20)
        }
    }

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        G1Service.start(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setShowWhenLocked(true)
        communicator.start()
        lifecycleScope.launch {
            communicator.state.map { it.settings.keyMap }.distinctUntilChanged().collect { keyMap = KeyMap.parse(it) }
        }
        val missing = PermissionState.all().filterNot {
            checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) G1Service.start(this) else permissions.launch(missing.toTypedArray())

        setContent { AppScreen(communicator, controllerLog, onRequestPermissions = { permissions.launch(PermissionState.all()) }) }
    }

    override fun onPause() {
        super.onPause()
        input.reset()
    }

    private fun isGamepad(e: android.view.InputEvent): Boolean {
        val s = e.source
        return (s and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (s and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (s and InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD
    }

    // Fehlalarm von Lint: super.dispatchKeyEvent ist die öffentliche Activity-Methode (androidx-Annotation nur für KeyEventDispatcher)
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (communicator.learnTalkKey.value && isGamepad(event)) {
            // „Sprechtaste anlernen“ (Spec 002): erste Gamepad-Taste übernehmen, Loslassen schlucken
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                val learned = keyMap.withTalkKey(event.keyCode)
                keyMap = learned
                controllerLog.add("Sprechtaste: ${KeyEvent.keyCodeToString(event.keyCode)}")
                communicator.learnTalkKey.value = false
                input.reset()
                lifecycleScope.launch { communicator.settings.setKeyMap(learned.serialize()) }
            }
            return true
        }
        val b: Button? = keyMap.buttonFor(event.keyCode)
        if (b == null || !isGamepad(event)) return super.dispatchKeyEvent(event)
        val now = SystemClock.uptimeMillis()
        when (event.action) {
            KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) {
                controllerLog.add("Taste ${KeyEvent.keyCodeToString(event.keyCode)} ↓ → $b")
                input.press(b, now)
            }
            KeyEvent.ACTION_UP -> {
                controllerLog.add("Taste ${KeyEvent.keyCodeToString(event.keyCode)} ↑")
                input.release(b, now)
            }
        }
        scheduleTick()
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_MOVE && isGamepad(event)) {
            val x = event.getAxisValue(MotionEvent.AXIS_HAT_X)
            val y = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            if (x != 0f || y != 0f) controllerLog.add("Achse HAT x=$x y=$y")
            input.hat(x, y, SystemClock.uptimeMillis())
            scheduleTick()
            return true
        }
        return super.dispatchGenericMotionEvent(event)
    }

    private fun scheduleTick() {
        handler.removeCallbacks(ticker)
        if (input.needsTick) handler.postDelayed(ticker, 20)
    }
}
