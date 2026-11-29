package de.pocketconcierge.g1.audio

import de.pocketconcierge.g1.audio.RecordingGate.Phase
import de.pocketconcierge.g1.audio.RecordingGate.StopAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingGateTest {

    @Test fun normalRun() {
        val g = RecordingGate()
        assertTrue(g.tryStart())
        assertFalse(g.started())
        assertEquals(Phase.ACTIVE, g.phase)
        assertEquals(StopAction.STOP_NOW, g.requestStop())
        assertEquals(Phase.STOPPING, g.phase)
        g.reset()
        assertEquals(Phase.IDLE, g.phase)
    }

    @Test fun releaseBeforeMicAcknowledged() {
        val g = RecordingGate()
        assertTrue(g.tryStart())
        // A losgelassen, während die Brille das Mikrofon noch einschaltet
        assertEquals(StopAction.DEFERRED, g.requestStop())
        // Start abgeschlossen → muss sofort stoppen
        assertTrue(g.started())
        assertEquals(Phase.STOPPING, g.phase)
        // weitere Stopps (z. B. 30-s-Grenze) laufen ins Leere
        assertEquals(StopAction.IGNORE, g.requestStop())
    }

    @Test fun duplicateStartRejected() {
        val g = RecordingGate()
        assertTrue(g.tryStart())
        assertFalse(g.tryStart())
        g.started()
        assertFalse(g.tryStart())
        g.requestStop()
        assertFalse(g.tryStart())
        g.reset()
        assertTrue(g.tryStart())
    }

    @Test fun failedStartAllowsNewAttemptAndForgetsStop() {
        val g = RecordingGate()
        g.tryStart()
        g.requestStop()
        g.reset() // Mikrofon antwortet nicht
        assertTrue(g.tryStart())
        assertFalse(g.started())
        assertEquals(Phase.ACTIVE, g.phase)
    }

    @Test fun stopWhenIdleIgnored() {
        assertEquals(StopAction.IGNORE, RecordingGate().requestStop())
    }
}
