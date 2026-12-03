package de.pocketconcierge.g1.tiles

import de.pocketconcierge.g1.input.Command
import de.pocketconcierge.g1.session.Interaction

/**
 * Bedienlogik im Format tiles-1, ohne Android (nach clients/r1/app.js im Server-Repo):
 * eine Basis (Tageskarte) und offene Fenster; gezeigt wird das älteste offene Fenster, sonst die Basis.
 * Fokus und Seiten gelten für das gezeigte Raster. Nicht threadsicher: Aufrufer serialisiert.
 */
class TileSession(
    private val composer: TileComposer,
    private val newId: () -> String,
    initial: List<TileEnvelope> = emptyList(),
    initialSince: Long = 0,
) {
    private val cards = ArrayList<TileEnvelope>()
    private val pending = HashMap<Long, List<PendingCell>>()

    var since: Long = initialSince
        private set
    var cursor = TileCursor()
        private set
    var info: String = ""
    var recording: String? = null

    init {
        add(initial)
        since = maxOf(since, initialSince)
    }

    val envelopes: List<TileEnvelope> get() = cards.toList()
    val base: TileEnvelope? get() = cards.lastOrNull { it.isBase }
    val windows: List<TileEnvelope> get() = cards.filter { !it.isBase }
    val current: TileEnvelope? get() = windows.firstOrNull() ?: base

    /** Statuszeile im Feld `st`: Aufnahme vor Hinweis, dazu die Zahl weiterer Fenster und die Seite. */
    fun status(): String {
        val more = (windows.size - 1).takeIf { it > 0 }?.let { "$it weitere · " } ?: ""
        val c = current
        val pages = c?.let { composer.pageCount(it.raster, it.isBase) } ?: 1
        val page = if (c != null && pages > 1) " · S${composer.pageOf(c.raster, c.isBase, cursor.scroll) + 1}/$pages" else ""
        // „●“ gibt es in der Schrift nicht, „•“ schon (wie der R1-Client)
        return more + (recording ?: info).replace('●', '•') + page
    }

    fun view(): TileView {
        val b = base
        val w = windows.firstOrNull()
        return TileView(
            base = b?.raster,
            window = w?.raster,
            cursor = cursor,
            basePending = b?.let { pending[it.id] }.orEmpty(),
            windowPending = w?.let { pending[it.id] }.orEmpty(),
            status = status(),
        )
    }

    /** Hüllen einsortieren: gleiche id ignorieren; gleicher key, gleicher job oder neue Basis ersetzt. Rückgabe: neu. */
    fun add(list: List<TileEnvelope>): Int {
        val before = current
        val target = before?.raster?.targets?.getOrNull(cursor.focus)
        var added = 0
        for (env in list) {
            since = maxOf(since, env.id)
            if (cards.any { it.id == env.id }) continue
            val drop = cards.filter {
                (env.key != null && it.key == env.key) || (env.job != null && it.job == env.job) || (env.isBase && it.isBase)
            }
            drop.forEach { pending.remove(it.id) }
            cards.removeAll(drop.toSet())
            cards += env
            added++
        }
        if (added == 0) return 0
        val open = windows
        if (open.size > MAX_WINDOWS) {
            val old = open.take(open.size - MAX_WINDOWS).toSet()
            old.forEach { pending.remove(it.id) }
            cards.removeAll(old)
        }
        keepFocus(before, target)
        return added
    }

    /** Bestand des Servers (Spec 044): alles andere verwerfen. null = Feld fehlte, nichts tun. */
    fun applyBestand(ids: Set<Long>?) {
        if (ids == null) return
        forget(cards.filter { it.id !in ids })
    }

    /** Ereignis `entfernt` bzw. 410: Karte(n) verwerfen. */
    fun remove(id: Long?, key: String?) {
        forget(cards.filter { (id != null && it.id == id) || (key != null && it.key == key) })
    }

    private fun forget(gone: List<TileEnvelope>) {
        if (gone.isEmpty()) return
        val before = current
        gone.forEach { pending.remove(it.id) }
        cards.removeAll(gone.toSet())
        if (current !== before) cursor = TileCursor()
    }

    /** Server gewechselt bzw. Formatwechsel. */
    fun reset() {
        cards.clear(); pending.clear(); since = 0; cursor = TileCursor()
    }

    private fun keepFocus(before: TileEnvelope?, target: FocusTarget?) {
        val c = current
        if (before == null || c == null || before.key == null || before.key != c.key) { cursor = TileCursor(); return }
        val f = c.raster.targets
        val same = target?.action?.let { a -> f.indexOfFirst { it.action != null && it.action.item == a.item && it.action.value == a.value } } ?: -1
        val focus = if (same >= 0) same else cursor.focus.coerceIn(0, maxOf(0, f.size - 1))
        cursor = TileCursor(focus, composer.reveal(c.raster, c.isBase, focus, cursor.scroll))
    }

    /** Befehl aus Controller, TouchBar oder Handy. Rückgabe: zu sendende Interaktion. */
    fun handle(cmd: Command): Interaction? {
        val c = current ?: return null
        when (cmd) {
            Command.Up, Command.Down -> cursor = composer.step(c.raster, c.isBase, cursor, if (cmd == Command.Up) -1 else 1)
            Command.Left, Command.Right -> cursor = composer.page(c.raster, c.isBase, cursor, if (cmd == Command.Left) -1 else 1)
            Command.Confirm -> return activate(c)
            Command.Back -> return if (c.isBase) null else dismiss(c, sent = false)
            Command.TalkStart, Command.TalkStop -> Unit
        }
        return null
    }

    /** Fokusziel antippen (Vorschau): Index setzen und ausführen. */
    fun activateAt(i: Int): Interaction? {
        val c = current ?: return null
        if (i !in c.raster.targets.indices) return null
        cursor = cursor.copy(focus = i)
        return activate(c)
    }

    private fun activate(c: TileEnvelope): Interaction? {
        val f = c.raster.targets.getOrNull(cursor.focus) ?: return null
        if (!composer.isShown(c.raster, c.isBase, cursor)) return null
        if (f.close) return dismiss(c, sent = false)
        val a = f.action ?: return null
        val label = when (a.action) {
            "check" -> "vorgemerkt"
            "uncheck" -> "wieder offen"
            else -> a.value ?: a.action
        }
        val i = Interaction(id = newId(), card = c.id, action = a.action, value = a.value, item = a.item, label = label)
        if (f.pending.isNotEmpty()) pending[c.id] = pending[c.id].orEmpty() + f.pending
        if (a.action == "choose" && !c.isBase) dismiss(c, sent = true)
        return i
    }

    /** Fenster lokal schließen; ohne vorherige Auswahl dem Server `close` melden (nur einmal, ohne Wiederholung). */
    private fun dismiss(c: TileEnvelope, sent: Boolean): Interaction? {
        if (c.isBase) return null
        pending.remove(c.id)
        cards.remove(c)
        cursor = TileCursor()
        return if (sent) null else Interaction(id = newId(), card = c.id, action = "close", label = "geschlossen", once = true)
    }

    companion object {
        const val MAX_WINDOWS = 30
    }
}
