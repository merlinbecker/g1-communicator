package de.pocketconcierge.g1.render

import de.pocketconcierge.g1.card.Card
import de.pocketconcierge.g1.card.Element

/**
 * Textmodus der Brille (Befehl 0x4E), wenn die Bildübertragung nicht trägt: dieselbe Information,
 * reduziert auf höchstens 5 Zeilen (Demo: 488 px Breite, Schriftgröße 21, etwa 40 Zeichen je Zeile).
 */
object TextFallback {
    const val LINES = 5
    const val COLS = 40

    fun format(card: Card?, view: ViewState, nav: NavInfo): String {
        if (card == null) return listOfNotNull("Pocket Concierge", "A halten und sprechen", nav.recording ?: nav.info.ifEmpty { null })
            .joinToString("\n")
        val lines = mutableListOf<String>()
        val head = "${card.title}  ${nav.index}/${nav.total}"
        lines += clip(nav.recording ?: head)
        if (view.actionsOpen) {
            val actions = CardAction.forCard(card, card.checklistItems.getOrNull(view.focus), view.pending)
            val first = (view.actionFocus - (LINES - 2)).coerceAtLeast(0)
            actions.drop(first).take(LINES - 1).forEachIndexed { i, a ->
                lines += clip((if (first + i == view.actionFocus) "> " else "  ") + strip(a.label))
            }
            return lines.joinToString("\n")
        }
        val body = mutableListOf<String>()
        var f = 0
        for (e in card.elements) {
            when (e) {
                is Element.Text -> body += wrap(strip(e.s))
                is Element.Bullets -> e.items.take(6).forEach { body += clip("• " + strip(it)) }
                is Element.Kv -> body += clip("${strip(e.k)}: ${strip(e.v)}")
                is Element.Bar -> body += clip("${strip(e.label)} ${(e.value.coerceIn(0.0, 1.0) * 100).toInt()} %")
                is Element.Checklist -> e.items.take(6).forEach { item ->
                    val p = view.pending[item.id]
                    val done = if (p != null) p == "check" else item.done
                    val mark = if (p != null) "[~]" else if (done) "[x]" else "[ ]"
                    body += clip((if (f == view.focus) ">" else " ") + mark + " " + strip(item.s))
                    f++
                }
                Element.Sep, is Element.Icon, is Element.Unknown -> Unit
            }
        }
        val room = LINES - 2
        val start = (view.page * room).coerceAtMost(maxOf(0, body.size - 1))
        lines += body.drop(start).take(room)
        lines += clip(if (card.choices.isNotEmpty() || card.checklistItems.isNotEmpty()) "A Aktionen" else nav.info)
        return lines.joinToString("\n")
    }

    private fun strip(s: String) = RichText.clean(s).replace("*", "").replace("_", "")

    private fun clip(s: String) = if (s.length <= COLS) s else s.take(COLS - 1) + "…"

    private fun wrap(s: String): List<String> {
        val out = mutableListOf<String>()
        var line = StringBuilder()
        for (w in s.split(' ').filter { it.isNotEmpty() }) {
            if (line.isNotEmpty() && line.length + 1 + w.length > COLS) { out += line.toString(); line = StringBuilder() }
            if (line.isNotEmpty()) line.append(' ')
            line.append(w)
        }
        if (line.isNotEmpty()) out += clip(line.toString())
        return out
    }
}
