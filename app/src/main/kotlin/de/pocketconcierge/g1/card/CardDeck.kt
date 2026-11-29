package de.pocketconcierge.g1.card

/**
 * Die lokal gehaltenen Karten (höchstens [MAX_CARDS]) mit den Einsortierregeln der Web-UI
 * (server/web/app.js, addCards): doppelte seq ignorieren, gleicher `key` ersetzt, ein Ergebnis
 * ersetzt die Statuskarten desselben Jobs, eine Statuskarte nach dem Ergebnis entfällt.
 */
class CardDeck(initial: List<Card> = emptyList(), initialSince: Long = 0) {
    var cards: List<Card> = initial.takeLast(MAX_CARDS)
        private set

    /** Höchste gesehene seq (Cursor für /events und /inbox). */
    var since: Long = initialSince
        private set

    data class AddResult(val added: Int, val removedIds: Set<Long>)

    fun add(list: List<Card>): AddResult {
        var added = 0
        val removed = HashSet<Long>()
        var current = cards
        for (card in list) {
            val id = card.id ?: continue
            since = maxOf(since, id)
            if (current.any { it.id == id }) continue
            if (card.kind == "status" && card.job != null &&
                current.any { it.job == card.job && it.kind != "status" }
            ) continue
            val drop = { c: Card ->
                (card.kind != "status" && card.job != null && c.job == card.job && c.kind == "status") ||
                    (card.key != null && c.key == card.key)
            }
            current.filter(drop).mapNotNullTo(removed) { it.id }
            current = current.filterNot(drop) + card
            added++
        }
        if (added > 0) {
            val trimmed = current.takeLast(MAX_CARDS)
            current.take(current.size - trimmed.size).mapNotNullTo(removed) { it.id }
            cards = trimmed
        }
        return AddResult(added, removed)
    }

    /** Karten und Cursor verwerfen (anderer Server: eigene seq-Nummern). */
    fun reset() {
        cards = emptyList()
        since = 0
    }

    companion object {
        const val MAX_CARDS = 30
    }
}
