package de.pocketconcierge.g1.audio

/**
 * Lebenszyklus einer Aufnahme: IDLE → STARTING → ACTIVE → STOPPING → IDLE.
 * Das Einschalten des Mikrofons dauert (BLE-Antwort). Ein Stopp in dieser Zeit (A schon losgelassen)
 * wird gemerkt und sofort nach dem Start ausgeführt, statt verloren zu gehen. Ein zweiter Start
 * während einer laufenden Aufnahme wird abgewiesen.
 */
class RecordingGate {
    enum class Phase { IDLE, STARTING, ACTIVE, STOPPING }
    enum class StopAction { STOP_NOW, DEFERRED, IGNORE }

    var phase: Phase = Phase.IDLE
        private set
    private var stopPending = false

    /** true: Start darf beginnen. false: es läuft schon etwas. */
    @Synchronized fun tryStart(): Boolean {
        if (phase != Phase.IDLE) return false
        phase = Phase.STARTING
        stopPending = false
        return true
    }

    /** Start abgeschlossen. true: inzwischen kam ein Stopp, also sofort beenden (Phase ist dann STOPPING). */
    @Synchronized fun started(): Boolean {
        check(phase == Phase.STARTING) { "started() ohne tryStart()" }
        return if (stopPending) {
            phase = Phase.STOPPING
            stopPending = false
            true
        } else {
            phase = Phase.ACTIVE
            false
        }
    }

    @Synchronized fun requestStop(): StopAction = when (phase) {
        Phase.ACTIVE -> { phase = Phase.STOPPING; StopAction.STOP_NOW }
        Phase.STARTING -> { stopPending = true; StopAction.DEFERRED }
        Phase.STOPPING, Phase.IDLE -> StopAction.IGNORE
    }

    /** Start fehlgeschlagen oder Stopp beendet. */
    @Synchronized fun reset() {
        phase = Phase.IDLE
        stopPending = false
    }
}
