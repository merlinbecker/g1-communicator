package de.pocketconcierge.g1.input

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class InputMachineTest {
    private val out = mutableListOf<Command>()
    private val m = InputMachine(emit = { out += it })

    @Test fun shortPressConfirms() {
        m.press(Button.A, 0); m.tick(100); m.release(Button.A, 200)
        assertEquals(listOf(Command.Confirm), out)
    }

    @Test fun longPressTalks() {
        m.press(Button.A, 0); m.tick(260)
        assertEquals(listOf(Command.TalkStart), out)
        m.release(Button.A, 3000)
        assertEquals(listOf(Command.TalkStart, Command.TalkStop), out)
    }

    @Test fun longPressDetectedOnReleaseWithoutTick() {
        m.press(Button.A, 0); m.release(Button.A, 400)
        assertEquals(listOf(Command.TalkStart, Command.TalkStop), out)
    }

    @Test fun upRepeatsDownToo() {
        m.press(Button.UP, 0)
        m.tick(399); m.tick(400); m.tick(640)
        m.release(Button.UP, 650); m.tick(1000)
        assertEquals(List(4) { Command.Up }, out)
    }

    @Test fun leftRightNoRepeat() {
        m.press(Button.LEFT, 0); m.tick(2000); m.release(Button.LEFT, 2100)
        m.press(Button.RIGHT, 2200)
        assertEquals(listOf(Command.Left, Command.Right), out)
    }

    @Test fun keyAndHatCountOnce() {
        m.press(Button.DOWN, 0); m.hat(0f, 1f, 1)
        m.release(Button.DOWN, 50); m.hat(0f, 0f, 51)
        m.hat(1f, 0f, 60); m.hat(0f, 0f, 70)
        assertEquals(listOf(Command.Down, Command.Right), out)
    }

    @Test fun resetStopsTalking() {
        m.press(Button.A, 0); m.tick(300); m.reset()
        assertEquals(listOf(Command.TalkStart, Command.TalkStop), out)
        m.release(Button.A, 400)
        assertEquals(2, out.size)
    }

    @Test fun keyMapRoundTrip() {
        assertEquals(KeyMap.SWAPPED_AB, KeyMap.parse(KeyMap.SWAPPED_AB.serialize()))
        assertEquals(KeyMap.DEFAULT, KeyMap.parse("unsinn"))
        assertEquals(Button.B, KeyMap.SWAPPED_AB.buttonFor(KeyMap.KEYCODE_BUTTON_A))
    }

    // ------------------------------------------------------------ Spec 002: USB-Gamepad, Sprechtaste

    @Test fun talkKeyStartsImmediatelyAndStopsOnRelease() {
        m.press(Button.TALK, 0)
        assertEquals(listOf(Command.TalkStart), out)
        assertFalse(m.needsTick) // kein Warten auf 250 ms
        m.release(Button.TALK, 5000)
        assertEquals(listOf(Command.TalkStart, Command.TalkStop), out)
    }

    @Test fun talkKeyShortTapStillStartsAndStops() {
        m.press(Button.TALK, 0); m.release(Button.TALK, 30)
        assertEquals(listOf(Command.TalkStart, Command.TalkStop), out)
    }

    @Test fun talkKeyResetStops() {
        m.press(Button.TALK, 0); m.reset()
        assertEquals(listOf(Command.TalkStart, Command.TalkStop), out)
        m.release(Button.TALK, 100)
        assertEquals(2, out.size)
    }

    @Test fun aDuringTalkKeyNeitherConfirmsNorStartsTwice() {
        m.press(Button.TALK, 0)
        m.press(Button.A, 10); m.tick(500); m.release(Button.A, 600)
        m.release(Button.TALK, 700)
        assertEquals(listOf(Command.TalkStart, Command.TalkStop), out)
    }

    @Test fun talkKeyIgnoredWhileALongPressTalks() {
        m.press(Button.A, 0); m.tick(300)
        m.press(Button.TALK, 400); m.release(Button.TALK, 500)
        m.release(Button.A, 900)
        assertEquals(listOf(Command.TalkStart, Command.TalkStop), out)
    }

    @Test fun usbMapUsesAForTalkAndXForConfirm() {
        val k = KeyMap.USB_PTT
        assertEquals(Button.TALK, k.buttonFor(KeyMap.KEYCODE_BUTTON_A))
        assertEquals(Button.A, k.buttonFor(KeyMap.KEYCODE_BUTTON_X))
        assertEquals(Button.B, k.buttonFor(KeyMap.KEYCODE_BUTTON_B))
        assertEquals(Button.DOWN, k.buttonFor(KeyMap.KEYCODE_DPAD_DOWN))
        assertEquals(KeyMap.KEYCODE_BUTTON_A, k.talkKey)
        assertEquals(k, KeyMap.parse(k.serialize()))
        assertNull(KeyMap.DEFAULT.talkKey)
        assertNull(KeyMap.SWAPPED_AB.talkKey)
    }

    @Test fun learnTalkKey() {
        // Anlernen auf Y: Y spricht, A ist wieder frei und übernimmt „A“ (aktivieren) nicht doppelt
        val y = KeyMap.USB_PTT.withTalkKey(KeyMap.KEYCODE_BUTTON_Y)
        assertEquals(Button.TALK, y.buttonFor(KeyMap.KEYCODE_BUTTON_Y))
        assertNull(y.buttonFor(KeyMap.KEYCODE_BUTTON_A))
        assertEquals(Button.A, y.buttonFor(KeyMap.KEYCODE_BUTTON_X))
        assertEquals(1, y.map.values.count { it == Button.TALK })
        // Anlernen aus der Xbox-Belegung: es entsteht die USB-Belegung mit der gelernten Taste
        val fromXbox = KeyMap.DEFAULT.withTalkKey(KeyMap.KEYCODE_BUTTON_Y)
        assertEquals(Button.TALK, fromXbox.buttonFor(KeyMap.KEYCODE_BUTTON_Y))
        assertEquals(Button.A, fromXbox.buttonFor(KeyMap.KEYCODE_BUTTON_X))
        // Anlernen auf X (bisher „A“): die alte Sprechtaste A wird wieder „A“, damit Aktionen erreichbar bleiben
        val x = KeyMap.USB_PTT.withTalkKey(KeyMap.KEYCODE_BUTTON_X)
        assertEquals(Button.TALK, x.buttonFor(KeyMap.KEYCODE_BUTTON_X))
        assertEquals(Button.A, x.buttonFor(KeyMap.KEYCODE_BUTTON_A))
    }

    @Test fun usbMapThroughMachine() {
        val k = KeyMap.USB_PTT
        m.press(k.buttonFor(KeyMap.KEYCODE_BUTTON_A)!!, 0)
        m.release(k.buttonFor(KeyMap.KEYCODE_BUTTON_A)!!, 2000)
        m.press(k.buttonFor(KeyMap.KEYCODE_BUTTON_X)!!, 3000)
        m.release(k.buttonFor(KeyMap.KEYCODE_BUTTON_X)!!, 3050)
        assertEquals(listOf(Command.TalkStart, Command.TalkStop, Command.Confirm), out)
    }
}
