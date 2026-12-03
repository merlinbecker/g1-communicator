package de.pocketconcierge.g1.session

import de.pocketconcierge.g1.card.Card
import de.pocketconcierge.g1.card.CardDeck
import de.pocketconcierge.g1.input.Command
import de.pocketconcierge.g1.render.CardAction
import de.pocketconcierge.g1.render.NavInfo
import de.pocketconcierge.g1.render.RenderProfile
import de.pocketconcierge.g1.render.RenderResult
import de.pocketconcierge.g1.render.ViewState

/** Interaktion für POST /interaction. id ist eindeutig und bleibt bei Wiederholungen gleich. */
data class Interaction(
    val id: String,
    val card: Long?,
    val action: String,
    val value: String? = null,
    val item: String? = null,
    /** Für die Statuszeile, z. B. „vorgemerkt“. */
    val label: String,
    /** Nur einmal senden, ohne Wiederholung und ohne Meldung (z. B. `close`, Spec 045 im Server-Repo). */
    val once: Boolean = false,
)

/** Momentaufnahme für UI und Brille. */
data class SessionSnapshot(
    val card: Card?,
    val view: ViewState,
    val nav: NavInfo,
    val cards: List<Card>,
    val since: Long,
)

/**
 * Bedienlogik der Kartenansicht, nachgebaut nach server/web/app.js (Spec 012 im Server-Repo), ohne Android.
 * Navigation richtet sich nach dem Brillenprofil (Seiten), die Handy-Vorschau 400×240 scrollt zusätzlich.
 *
 * Nicht threadsicher: Aufrufer serialisiert (im Dienst ein einzelner Coroutine-Kontext).
 */
class CardSession(
    private val layout: (RenderProfile, Card?, ViewState, NavInfo) -> RenderResult,
    private val newId: () -> String,
    initialCards: List<Card> = emptyList(),
    initialSince: Long = 0,
) {
    val deck = CardDeck(initialCards, initialSince)

    /** 1-basiert wie in der Web-UI; 0 = keine Karte. */
    var index: Int = deck.cards.size
        private set
    var view = ViewState()
        private set
    private val pending = HashMap<Long, MutableMap<String, String>>()
    var info: String = ""
        private set
    var recording: String? = null
        private set
    /** Ruhemodus: Brille zeigt nichts, Karten werden gesammelt (F6). */
    var silent: Boolean = false
        private set

    val current: Card? get() = deck.cards.getOrNull(index - 1)

    fun nav() = NavInfo(index, deck.cards.size, info, recording)

    fun snapshot() = SessionSnapshot(current, viewWithPending(), nav(), deck.cards, deck.since)

    private fun viewWithPending(): ViewState = view.copy(pending = current?.id?.let { pending[it] }?.toMap() ?: emptyMap())

    private fun g1Layout() = layout(RenderProfile.G1_576X136, current, viewWithPending(), nav())

    private fun phoneLayout() = layout(RenderProfile.CARD_400X240, current, viewWithPending(), nav())

    /** Neue Karten vom Server; springt wie die Web-UI auf die neueste. Rückgabe: Zahl neuer Karten. */
    fun addCards(list: List<Card>): Int {
        val r = deck.add(list)
        r.removedIds.forEach { pending.remove(it) }
        if (r.added > 0) {
            info = ""
            show(deck.cards.size)
        }
        return r.added
    }

    fun show(i: Int) {
        index = i.coerceIn(if (deck.cards.isEmpty()) 0 else 1, deck.cards.size)
        view = ViewState()
    }

    fun setInfo(s: String) { info = s }

    fun setRecording(s: String?) { recording = s }

    fun setSilent(on: Boolean) { silent = on }

    /** Ein anderer Server hat einen eigenen Cursor und eigene Karten-/Checklisten-IDs. */
    fun resetServer() {
        deck.reset()
        pending.clear()
        index = 0
        view = ViewState()
        info = ""
    }

    /** Verarbeitet einen Befehl. Rückgabe: zu sendende Interaktion oder null. */
    fun handle(cmd: Command): Interaction? {
        when (cmd) {
            Command.Up -> moveFocus(-1)
            Command.Down -> moveFocus(1)
            Command.Left -> page(-1)
            Command.Right -> page(1)
            Command.Confirm -> return activate()
            Command.Back -> back()
            Command.TalkStart, Command.TalkStop -> Unit // Aufnahme steuert der Dienst
        }
        return null
    }

    /** Tipp auf die Handy-Vorschau (Koordinaten im 400×240-Bild). */
    fun tap(x: Int, y: Int): Interaction? {
        val l = phoneLayout()
        val hit = l.hits.firstOrNull { it.contains(x, y) }
        return when {
            hit?.action != null -> confirm(hit.action)
            view.actionsOpen -> { back(); null }
            hit?.focus != null -> {
                view = view.copy(focus = hit.focus, page = l.focusPages.getOrElse(hit.focus) { view.page })
                activate()
            }
            else -> activate()
        }
    }

    private fun activate(): Interaction? {
        if (view.actionsOpen) return confirm(view.actionFocus)
        if (current == null || g1Layout().actions.isEmpty()) return null
        view = view.copy(actionsOpen = true, actionFocus = 0)
        return null
    }

    private fun back() {
        if (view.actionsOpen) view = view.copy(actionsOpen = false)
    }

    private fun confirm(i: Int): Interaction? {
        val card = current
        val a = g1Layout().actions.getOrNull(i)
        view = view.copy(actionsOpen = false)
        if (card == null || a == null) return null
        return when (a) {
            is CardAction.Pick -> Interaction(newId(), card.id, "choose", value = a.choice.value, label = a.choice.label)
            is CardAction.Item -> {
                card.id?.let { pending.getOrPut(it) { HashMap() }[a.item.id] = a.action }
                Interaction(
                    newId(), card.id, a.action, item = a.item.id,
                    label = if (a.action == "check") "vorgemerkt" else "wieder offen",
                )
            }
        }
    }

    private fun moveFocus(d: Int) {
        val g = g1Layout()
        if (view.actionsOpen) {
            val n = g.actions.size
            view = view.copy(actionFocus = (view.actionFocus + d).coerceIn(0, maxOf(0, n - 1)))
            return
        }
        val n = g.focusables.size
        if (n == 0) {
            // Ohne Checkliste: auf der Brille blättern, in der Vorschau scrollen
            val page = (view.page + d).coerceIn(0, g.pageCount - 1)
            view = view.copy(page = page, scroll = scrolled(d * 20))
            return
        }
        val focus = (view.focus + d).coerceIn(0, n - 1)
        view = view.copy(focus = focus, page = g.focusPages.getOrElse(focus) { view.page })
        val p = phoneLayout()
        if (p.hits.none { it.focus == focus }) view = view.copy(scroll = scrolled(d * 22))
    }

    private fun scrolled(dy: Int): Int {
        val p = phoneLayout()
        val max = maxOf(0, p.contentHeight - PHONE_CONTENT + 6)
        return (view.scroll + dy).coerceIn(0, max)
    }

    /** ←→: erst Seiten der aktuellen Karte (Brille), dann die nächste bzw. vorige Karte. Gesperrt bei offenem Overlay. */
    private fun page(d: Int) {
        if (view.actionsOpen) return
        val g = g1Layout()
        val target = view.page + d
        if (target in 0 until g.pageCount) {
            view = view.copy(page = target)
            return
        }
        val before = index
        show(index + d)
        if (d < 0 && index != before) {
            // Rückwärts auf die letzte Seite der vorigen Karte
            val pages = g1Layout().pageCount
            view = view.copy(page = pages - 1)
        }
    }

    companion object {
        /** Inhaltshöhe des Profils 400×240: 240 − Kopf 24 − Fuß 20. */
        const val PHONE_CONTENT = 196
    }
}
