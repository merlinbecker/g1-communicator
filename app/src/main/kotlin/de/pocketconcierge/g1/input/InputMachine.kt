package de.pocketconcierge.g1.input

/**
 * Logische Tasten der Bedienung (wie Playdate). [TALK] ist eine reine Sprechtaste (USB-Gamepad, Spec 002):
 * Drücken startet die Aufnahme sofort, Loslassen beendet sie, wie langes Drücken links an der TouchBar.
 */
enum class Button { UP, DOWN, LEFT, RIGHT, A, B, TALK }

/** Befehle an die Kartenbedienung, unabhängig von der Quelle (Controller, TouchBar, Handy). */
sealed interface Command {
    data object Up : Command
    data object Down : Command
    data object Left : Command
    data object Right : Command
    /** A kurz: Aktionen öffnen bzw. bestätigen. */
    data object Confirm : Command
    data object Back : Command
    data object TalkStart : Command
    data object TalkStop : Command
}

/**
 * Zustandsmaschine für Controller-Eingaben, ohne Android-Abhängigkeit (Zeit in ms von außen).
 * - A: bis [longPressMs] nach dem Drücken nichts; Loslassen vorher = [Command.Confirm], sonst
 *   [Command.TalkStart] und beim Loslassen [Command.TalkStop].
 * - ↑↓ wiederholen nach [repeatDelayMs] alle [repeatIntervalMs]; ←→ wiederholen nicht.
 * - [Button.TALK]: Drücken = [Command.TalkStart] sofort, Loslassen = [Command.TalkStop] (Push-to-Talk).
 * - Druck und Loslassen, die über Taste und Hat-Achse doppelt kommen, zählen einmal.
 *
 * Aufrufer: [press]/[release] bei Tastenereignissen, [hat] bei Achswerten, [tick] regelmäßig
 * (z. B. alle 20 ms, solange [needsTick] wahr ist). Ausgaben gehen an [emit].
 */
class InputMachine(
    private val emit: (Command) -> Unit,
    private val longPressMs: Long = 250,
    private val repeatDelayMs: Long = 400,
    private val repeatIntervalMs: Long = 120,
) {
    private enum class Source { KEY, HAT }

    private val held = HashMap<Button, MutableSet<Source>>()
    private var aDownAt: Long? = null
    private var talking = false
    private var talkKey = false
    private var repeatButton: Button? = null
    private var nextRepeat = 0L
    private var hatX = 0
    private var hatY = 0

    val needsTick: Boolean get() = (aDownAt != null && !talking) || repeatButton != null

    fun press(b: Button, now: Long) = down(b, Source.KEY, now)

    fun release(b: Button, now: Long) = up(b, Source.KEY, now)

    /** Hat-Achsen: x, y jeweils -1, 0 oder +1 (gerundet). */
    fun hat(x: Float, y: Float, now: Long) {
        val nx = Math.round(x).coerceIn(-1, 1)
        val ny = Math.round(y).coerceIn(-1, 1)
        if (nx != hatX) {
            axisButton(hatX, Button.LEFT, Button.RIGHT)?.let { up(it, Source.HAT, now) }
            hatX = nx
            axisButton(nx, Button.LEFT, Button.RIGHT)?.let { down(it, Source.HAT, now) }
        }
        if (ny != hatY) {
            axisButton(hatY, Button.UP, Button.DOWN)?.let { up(it, Source.HAT, now) }
            hatY = ny
            axisButton(ny, Button.UP, Button.DOWN)?.let { down(it, Source.HAT, now) }
        }
    }

    private fun axisButton(v: Int, neg: Button, pos: Button) = when (v) { -1 -> neg; 1 -> pos; else -> null }

    private fun down(b: Button, src: Source, now: Long) {
        val set = held.getOrPut(b) { mutableSetOf() }
        val first = set.isEmpty()
        set += src
        if (!first) return // schon gedrückt (Taste und Achse gleichzeitig oder Auto-Repeat des Systems)
        when (b) {
            Button.A -> { aDownAt = now; talking = false }
            Button.B -> emit(Command.Back)
            Button.TALK -> if (!talking) { talkKey = true; emit(Command.TalkStart) }
            Button.UP, Button.DOWN -> {
                emit(if (b == Button.UP) Command.Up else Command.Down)
                repeatButton = b
                nextRepeat = now + repeatDelayMs
            }
            Button.LEFT -> emit(Command.Left)
            Button.RIGHT -> emit(Command.Right)
        }
    }

    private fun up(b: Button, src: Source, now: Long) {
        val set = held[b] ?: return
        if (!set.remove(src)) return
        if (set.isNotEmpty()) return
        when (b) {
            Button.A -> {
                tick(now)
                if (talking) emit(Command.TalkStop) else if (aDownAt != null && !talkKey) emit(Command.Confirm)
                aDownAt = null
                talking = false
            }
            Button.TALK -> if (talkKey) { talkKey = false; emit(Command.TalkStop) }
            Button.UP, Button.DOWN -> if (repeatButton == b) repeatButton = null
            else -> Unit
        }
    }

    fun tick(now: Long) {
        val a = aDownAt
        if (a != null && !talking && !talkKey && now - a >= longPressMs) {
            talking = true
            emit(Command.TalkStart)
        }
        val r = repeatButton
        while (r != null && now >= nextRepeat) {
            emit(if (r == Button.UP) Command.Up else Command.Down)
            nextRepeat += repeatIntervalMs
        }
    }

    /** Alles loslassen (z. B. Controller getrennt, App im Hintergrund). Laufendes Sprechen wird beendet. */
    fun reset() {
        if (talking || talkKey) emit(Command.TalkStop)
        held.clear(); aDownAt = null; talking = false; talkKey = false; repeatButton = null; hatX = 0; hatY = 0
    }
}

/**
 * Zuordnung Android-Tastencode → Taste. Standard wie docs/kontext/07-controller.md, umstellbar.
 * Werte sind die Konstanten aus android.view.KeyEvent (hier als Zahlen, damit die Logik ohne Android testbar bleibt).
 */
data class KeyMap(val map: Map<Int, Button>) {
    fun buttonFor(keyCode: Int): Button? = map[keyCode]

    fun serialize(): String = map.entries.joinToString(",") { "${it.key}:${it.value.name}" }

    /** Tastencode der Sprechtaste oder null (Belegung ohne Push-to-Talk). */
    val talkKey: Int? get() = map.entries.firstOrNull { it.value == Button.TALK }?.key

    /**
     * „Sprechtaste anlernen“: [keyCode] wird die Sprechtaste. Die bisherige Sprechtaste entfällt; was [keyCode] vorher
     * war, wird überschrieben. Hatte die Belegung keine Sprechtaste, entsteht eine USB-Belegung mit dieser Taste.
     */
    fun withTalkKey(keyCode: Int): KeyMap {
        val base = if (talkKey == null) USB_PTT.map else map
        val rest = base.filterValues { it != Button.TALK } - keyCode
        // A muss erreichbar bleiben: ging die Taste für A verloren, übernimmt X bzw. die alte Sprechtaste
        val withA = if (Button.A in rest.values) rest else rest + ((talkKey?.takeIf { it != keyCode } ?: KEYCODE_BUTTON_X) to Button.A)
        return KeyMap(withA + (keyCode to Button.TALK))
    }

    companion object {
        const val KEYCODE_DPAD_UP = 19
        const val KEYCODE_DPAD_DOWN = 20
        const val KEYCODE_DPAD_LEFT = 21
        const val KEYCODE_DPAD_RIGHT = 22
        const val KEYCODE_BUTTON_A = 96
        const val KEYCODE_BUTTON_B = 97
        const val KEYCODE_BUTTON_X = 99
        const val KEYCODE_BUTTON_Y = 100

        val DEFAULT = KeyMap(
            mapOf(
                KEYCODE_DPAD_UP to Button.UP,
                KEYCODE_DPAD_DOWN to Button.DOWN,
                KEYCODE_DPAD_LEFT to Button.LEFT,
                KEYCODE_DPAD_RIGHT to Button.RIGHT,
                KEYCODE_BUTTON_A to Button.A,
                KEYCODE_BUTTON_B to Button.B,
            ),
        )

        /** Variante mit vertauschten A/B (z. B. Controller mit Nintendo-Belegung). */
        val SWAPPED_AB = KeyMap(DEFAULT.map + mapOf(KEYCODE_BUTTON_A to Button.B, KEYCODE_BUTTON_B to Button.A))

        /** USB-Gamepad (Spec 002): A = Sprechtaste (Push-to-Talk), X = aktivieren (sonst „A kurz“), B und Steuerkreuz wie Standard. */
        val USB_PTT = KeyMap(DEFAULT.map + mapOf(KEYCODE_BUTTON_A to Button.TALK, KEYCODE_BUTTON_X to Button.A))

        fun parse(s: String?): KeyMap {
            if (s.isNullOrBlank()) return DEFAULT
            val m = s.split(',').mapNotNull { part ->
                val (k, v) = part.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
                val code = k.trim().toIntOrNull() ?: return@mapNotNull null
                val b = Button.entries.firstOrNull { it.name == v.trim() } ?: return@mapNotNull null
                code to b
            }.toMap()
            return if (m.isEmpty()) DEFAULT else KeyMap(m)
        }
    }
}
