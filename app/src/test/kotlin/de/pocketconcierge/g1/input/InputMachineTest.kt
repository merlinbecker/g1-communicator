package de.pocketconcierge.g1.input

import org.junit.Assert.assertEquals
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
}
