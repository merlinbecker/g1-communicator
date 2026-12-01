package de.pocketconcierge.g1.card

import org.junit.Assert.assertEquals
import org.junit.Test

class CardDeckTest {
    private fun card(id: Long, kind: String? = null, job: String? = null, key: String? = null) =
        CardParser.parse(buildString {
            append("{\"id\":").append(id).append(",\"title\":\"c").append(id).append('"')
            kind?.let { append(",\"kind\":\"").append(it).append('"') }
            job?.let { append(",\"job\":\"").append(it).append('"') }
            key?.let { append(",\"key\":\"").append(it).append('"') }
            append("}")
        })

    @Test fun newServerStartsWithItsOwnCursor() {
        val d = CardDeck(initialSince = 9000)
        d.add(listOf(card(9001)))
        d.reset()
        assertEquals(0L, d.since)
        assertEquals(emptyList<Card>(), d.cards)
        d.add(listOf(card(1), card(2)))
        assertEquals(2L, d.since)
        assertEquals(listOf(1L, 2L), d.cards.map { it.id })
    }

    @Test fun ignoresDuplicatesAndTracksSince() {
        val d = CardDeck()
        assertEquals(2, d.add(listOf(card(1), card(2))).added)
        assertEquals(0, d.add(listOf(card(2))).added)
        assertEquals(2L, d.since)
    }

    @Test fun resultReplacesStatusOfSameJob() {
        val d = CardDeck()
        d.add(listOf(card(1, "status", "j"), card(2, "status", "j")))
        val r = d.add(listOf(card(3, "result", "j")))
        assertEquals(setOf(1L, 2L), r.removedIds)
        assertEquals(listOf(3L), d.cards.map { it.id })
        // späte Statuskarte nach dem Ergebnis entfällt, Cursor rückt trotzdem vor
        assertEquals(0, d.add(listOf(card(4, "status", "j"))).added)
        assertEquals(4L, d.since)
    }

    @Test fun sameKeyReplaces() {
        val d = CardDeck()
        d.add(listOf(card(1, key = "wetter"), card(2)))
        d.add(listOf(card(3, key = "wetter")))
        assertEquals(listOf(2L, 3L), d.cards.map { it.id })
    }

    @Test fun keepsAtMost30() {
        val d = CardDeck()
        val r = d.add((1L..35L).map { card(it) })
        assertEquals(CardDeck.MAX_CARDS, d.cards.size)
        assertEquals(6L, d.cards.first().id)
        assertEquals((1L..5L).toSet(), r.removedIds)
    }
}
