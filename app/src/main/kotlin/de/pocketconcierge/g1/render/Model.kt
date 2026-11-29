package de.pocketconcierge.g1.render

import de.pocketconcierge.g1.card.Card
import de.pocketconcierge.g1.card.ChecklistItem
import de.pocketconcierge.g1.card.Choice

/** Kartenprofil: Zielauflösung und Layoutregeln. */
enum class RenderProfile(val width: Int, val height: Int, val paged: Boolean) {
    /** Wie Web-UI und Playdate; Handy-Vorschau und Golden-Tests. */
    CARD_400X240(400, 240, paged = false),
    /** Brille Even Realities G1, 1-Bit-BMP 576×136 (docs/kontext/04-grafik.md). */
    G1_576X136(576, 136, paged = true),
}

/** Was der Nutzer gerade sieht: Scrollposition bzw. Seite, Fokus, Overlay, vorgemerkte Häkchen. */
data class ViewState(
    val scroll: Int = 0,
    val page: Int = 0,
    val focus: Int = 0,
    val actionsOpen: Boolean = false,
    val actionFocus: Int = 0,
    /** itemId → "check" | "uncheck" (sofort „vorgemerkt“, Spec 006 FR-016 im Server-Repo). */
    val pending: Map<String, String> = emptyMap(),
)

/** Position in der Kartenliste und Statuszeile. */
data class NavInfo(
    val index: Int,
    val total: Int,
    val info: String,
    /** Gesetzt während einer Aufnahme, z. B. „• Aufnahme 3 s“. Ersetzt die Position im Kopf der Brille. */
    val recording: String? = null,
)

sealed interface CardAction {
    val label: String

    data class Item(val item: ChecklistItem, val action: String, override val label: String) : CardAction
    data class Pick(val choice: Choice, override val label: String) : CardAction

    companion object {
        /** Erst Abhaken bzw. Wieder offen für den fokussierten Eintrag, dann die choices (DSL 1.2). */
        fun forCard(card: Card?, focused: ChecklistItem?, pending: Map<String, String>): List<CardAction> {
            val out = mutableListOf<CardAction>()
            if (focused != null) {
                val p = pending[focused.id]
                val done = if (p != null) p == "check" else focused.done
                out += Item(
                    focused, if (done) "uncheck" else "check",
                    "${if (done) "Wieder offen" else "✓ Abhaken"}: ${focused.s}",
                )
            }
            card?.choices?.forEach { out += Pick(it, it.label) }
            return out
        }
    }
}

/** Klickbarer Bereich (Handy-Vorschau): Fokus eines Checklisten-Eintrags oder Overlay-Zeile. */
data class Hit(val x: Int, val y: Int, val w: Int, val h: Int, val focus: Int? = null, val action: Int? = null) {
    fun contains(px: Int, py: Int) = px >= x && py >= y && px < x + w && py < y + h
}

class RenderResult(
    val bitmap: Bitmap1,
    val hits: List<Hit>,
    val focusables: List<ChecklistItem>,
    val actions: List<CardAction>,
    /** Höhe des Inhalts (Profil 400×240, für das Scrollen). */
    val contentHeight: Int,
    /** Seitenzahl (Brillenprofil), sonst 1. */
    val pageCount: Int,
    /** Seite je fokussierbarem Eintrag (Brillenprofil). */
    val focusPages: List<Int>,
)
