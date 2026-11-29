package de.pocketconcierge.g1.card

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardParserTest {
    @Test fun parsesAllElementTypes() {
        val c = CardParser.parse(
            """{"v":1,"id":7,"job":"j1","title":"Einkauf","kind":"result","elements":[
              {"t":"text","s":"Hallo *Welt*"},{"t":"list","items":["a","b"]},{"t":"icon","tile":3},
              {"t":"bar","value":0.5,"label":"Akku"},{"t":"kv","k":"Preis","val":12},{"t":"sep"},
              {"t":"checklist","items":[{"id":"m","s":"Milch","done":false},{"id":"b","s":"Brot","done":true}]},
              {"t":"zukunft","x":1}],
              "choices":[{"label":"Ja","value":"yes"},{"value":"no"}]}""",
        )
        assertEquals(7L, c.id)
        assertEquals("j1", c.job)
        assertEquals(8, c.elements.size)
        assertEquals(Element.Kv("Preis", "12"), c.elements[4])
        assertEquals(Element.Unknown("zukunft"), c.elements[7])
        assertEquals(listOf("m", "b"), c.checklistItems.map { it.id })
        assertTrue(c.checklistItems[1].done)
        assertEquals(Choice("no", "no"), c.choices[1])
    }

    @Test fun brokenJsonBecomesErrorCard() {
        val c = CardParser.parse("{kaputt", fallbackId = 5)
        assertEquals("error", c.kind)
        assertEquals(5L, c.id)
        assertEquals("Karte unlesbar", c.title)
    }

    @Test fun wrongFieldTypesDoNotCrash() {
        val c = CardParser.parse("""{"id":"x","title":3,"elements":{"no":"array"},"choices":5}""")
        assertEquals(null, c.id)
        assertEquals("3", c.title)
        assertTrue(c.elements.isEmpty())
        assertTrue(c.choices.isEmpty())
    }

    @Test fun jsLikeStringConversion() {
        val c = CardParser.parse("""{"id":1,"elements":[{"t":"kv","k":"A","val":0},{"t":"kv","k":"B","val":false},{"t":"bar","value":"x"}]}""")
        assertEquals(Element.Kv("A", ""), c.elements[0])
        assertEquals(Element.Kv("B", ""), c.elements[1])
        assertEquals(0.0, (c.elements[2] as Element.Bar).value, 0.0)
    }

    @Test fun roundTripRaw() {
        val c = CardParser.parse("""{"id":3,"title":"T","elements":[]}""")
        assertEquals(c, CardParser.parse(CardParser.toJsonString(c)))
    }
}
