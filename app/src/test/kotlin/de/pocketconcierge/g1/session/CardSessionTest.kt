package de.pocketconcierge.g1.session

import de.pocketconcierge.g1.TestAssets
import de.pocketconcierge.g1.card.CardParser
import de.pocketconcierge.g1.input.Command
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardSessionTest {
    private var n = 0
    private fun session() = CardSession(
        layout = { p, c, v, nav -> TestAssets.renderer.render(p, c, v, nav) },
        newId = { "g1-%012x".format(++n) },
    )

    private val checklist = CardParser.parse(
        """{"id":10,"title":"Einkauf","elements":[{"t":"checklist","items":[
          {"id":"m","s":"Milch","done":false},{"id":"b","s":"Brot","done":true}]}],
          "choices":[{"label":"Fertig","value":"done"}]}""",
    )
    private val plain = CardParser.parse("""{"id":11,"title":"Info","elements":[{"t":"text","s":"Hallo"}]}""")

    @Test fun switchingServerClearsCursorAndPendingCheckmarks() {
        val s = session()
        s.addCards(listOf(checklist, CardParser.parse("""{"id":9000,"title":"Alt"}""")))
        s.show(1)
        s.handle(Command.Confirm)
        s.handle(Command.Confirm)
        assertEquals("check", s.snapshot().view.pending["m"])
        s.setInfo("alter Server")
        s.resetServer()
        assertEquals(0L, s.snapshot().since)
        assertEquals(0, s.index)
        assertNull(s.current)
        assertEquals("", s.info)
        // Selbst dieselbe Karten-ID auf dem neuen Server darf keinen alten Haken erben.
        s.addCards(listOf(checklist.copy(id = 1)))
        assertEquals(1L, s.snapshot().since)
        s.addCards(listOf(checklist))
        assertTrue(s.snapshot().view.pending.isEmpty())
    }

    @Test fun jumpsToNewestCard() {
        val s = session()
        s.addCards(listOf(checklist, plain))
        assertEquals(2, s.index)
        s.handle(Command.Left)
        assertEquals(1, s.index)
        s.handle(Command.Left)
        assertEquals(1, s.index)
    }

    @Test fun checkItemMarksPending() {
        val s = session()
        s.addCards(listOf(checklist))
        assertNull(s.handle(Command.Confirm)) // Aktionen öffnen
        assertTrue(s.view.actionsOpen)
        val i = s.handle(Command.Confirm)!!
        assertEquals("check", i.action)
        assertEquals("m", i.item)
        assertEquals(10L, i.card)
        assertEquals("g1-000000000001", i.id)
        assertEquals("check", s.snapshot().view.pending["m"])
    }

    @Test fun secondItemOffersUncheckAndChoice() {
        val s = session()
        s.addCards(listOf(checklist))
        s.handle(Command.Down)
        assertEquals(1, s.view.focus)
        s.handle(Command.Confirm)
        s.handle(Command.Down)
        val i = s.handle(Command.Confirm)!!
        assertEquals("choose", i.action)
        assertEquals("done", i.value)
    }

    @Test fun backClosesOverlayAndPagesLocked() {
        val s = session()
        s.addCards(listOf(plain, checklist))
        s.handle(Command.Confirm)
        s.handle(Command.Left)
        assertEquals(2, s.index) // bei offenem Overlay kein Kartenwechsel
        s.handle(Command.Back)
        assertTrue(!s.view.actionsOpen)
    }

    @Test fun cardWithoutActionsDoesNotOpenOverlay() {
        val s = session()
        s.addCards(listOf(plain))
        assertNull(s.handle(Command.Confirm))
        assertTrue(!s.view.actionsOpen)
    }

    @Test fun longTextPagesOnGlasses() {
        val long = CardParser.parse(
            """{"id":12,"title":"Lang","elements":[""" +
                (1..12).joinToString(",") { "{\"t\":\"text\",\"s\":\"Zeile $it\"}" } + "]}",
        )
        val s = session()
        s.addCards(listOf(long))
        s.handle(Command.Right)
        assertEquals(1, s.view.page)
        assertEquals(1, s.index)
        s.handle(Command.Left)
        assertEquals(0, s.view.page)
    }
}
