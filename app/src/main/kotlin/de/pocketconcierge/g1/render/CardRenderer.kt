package de.pocketconcierge.g1.render

import de.pocketconcierge.g1.card.Card
import de.pocketconcierge.g1.card.ChecklistItem
import de.pocketconcierge.g1.card.Element
import de.pocketconcierge.g1.render.RichText.Companion.GLYPH_Y
import de.pocketconcierge.g1.render.RichText.Companion.LINE
import kotlin.math.floor

/**
 * Zeichnet eine Karte in ein 1-Bit-Bild, profilgesteuert. Nachbau von server/web/render.js:
 * Elementtypen, Kürzung, *fett* und _kursiv_, Kopf, Fußzeile „A Aktionen“, Aktionen-Overlay,
 * Fokus in Checklisten, „vorgemerkt“, Scrollen (400×240) bzw. Blättern (Brille).
 * Unbekannte Elementtypen werden übersprungen.
 */
class CardRenderer(private val assets: RenderAssets) {
    private val text = RichText(assets)

    /** Eine Zeile des Inhalts: Höhe (muss auf die Seite passen) und Vorschub bis zur nächsten Zeile. */
    private class Row(val h: Int, val advance: Int, val focus: Int? = null, val draw: (Canvas1, Int) -> Unit)

    private class Geometry(val width: Int, val pad: Int)

    fun render(profile: RenderProfile, card: Card?, view: ViewState, nav: NavInfo): RenderResult = when (profile) {
        RenderProfile.CARD_400X240 -> render400(card, view, nav)
        RenderProfile.G1_576X136 -> renderG1(card, view, nav)
    }

    // ---------------------------------------------------------------- Inhalt

    private fun rows(card: Card, view: ViewState, g: Geometry, focusables: MutableList<ChecklistItem>): List<Row> {
        val W = g.width
        val PAD = g.pad
        val out = mutableListOf<Row>()
        for (e in card.elements) {
            when (e) {
                is Element.Text -> {
                    val lines = text.wrap(e.s, W - 2 * PAD)
                    lines.forEachIndexed { i, line ->
                        val last = i == lines.lastIndex
                        out += Row(LINE, LINE + if (last) 2 else 0) { c, y -> text.drawLine(c, line, PAD, y, Ink.INK) }
                    }
                }
                is Element.Bullets -> e.items.take(MAX_ITEMS).forEach { item ->
                    out += Row(LINE, 20) { c, y ->
                        c.fillRect(PAD + 2, y + 8, 4, 2, Ink.INK)
                        c.fillRect(PAD + 3, y + 7, 2, 4, Ink.INK)
                        text.drawRich(c, item, PAD + 12, y, W - 2 * PAD - 12, Ink.INK)
                    }
                }
                is Element.Icon -> out += Row(16, 20) { c, y -> icon(c, e.tile, PAD, y, Ink.INK) }
                is Element.Bar -> {
                    val v = e.value.coerceIn(0.0, 1.0)
                    if (e.label.isNotEmpty()) {
                        // Wie in der Referenz nur eine Zeile Vorschub, auch bei umbrochener Beschriftung
                        out += Row(LINE, LINE) { c, y -> text.drawRich(c, e.label, PAD, y, W - 2 * PAD, Ink.INK) }
                    }
                    out += Row(10, 16) { c, y ->
                        c.strokeRect(PAD, y, W - 2 * PAD, 10, Ink.INK)
                        c.fillRect(PAD + 2, y + 2, floor((W - 2 * PAD - 4) * v).toInt(), 6, Ink.INK)
                    }
                }
                is Element.Kv -> out += Row(LINE, 20) { c, y ->
                    text.drawRich(c, e.k, PAD, y, W / 2, Ink.INK)
                    text.plain(c, e.v, W - PAD - text.width(e.v, true), y + GLYPH_Y, Ink.INK, bold = true)
                }
                Element.Sep -> out += Row(5, 10) { c, y -> c.fillRect(PAD, y + 4, W - 2 * PAD, 1, Ink.INK) }
                is Element.Checklist -> e.items.take(MAX_ITEMS).forEach { item ->
                    val f = focusables.size
                    focusables += item
                    out += Row(20, 22, focus = f) { c, y ->
                        val focused = view.focus == f
                        val p = view.pending[item.id]
                        val done = if (p != null) p == "check" else item.done
                        if (focused) c.fillRoundRect(PAD - 2, y, W - 2 * PAD + 4, 20, 4, Ink.INK)
                        val fg = if (focused) Ink.PAPER else Ink.INK
                        val box = when {
                            done && p == null -> TILE_BOX_DONE
                            p == "check" -> TILE_BOX_PENDING
                            else -> TILE_BOX_OPEN
                        }
                        tile(c, box, PAD, y + 2, fg)
                        if (p != null) icon(c, 4, W - PAD - 18, y + 2, fg) // vorgemerkt: Uhr rechts
                        text.drawRich(c, item.s, PAD + 20, y + 2, W - 2 * PAD - 44, fg, strike = done)
                    }
                }
                is Element.Unknown -> Unit // unbekannte Typen überspringen
            }
        }
        return out
    }

    // ---------------------------------------------------------------- Profil 400×240

    private fun render400(card: Card?, view: ViewState, nav: NavInfo): RenderResult {
        val W = 400; val H = 240; val HEADER = 24; val FOOTER = 20; val PAD = 8
        val bmp = Bitmap1(W, H)
        val c = Canvas1(bmp)
        c.clear(Ink.PAPER)
        val hits = mutableListOf<Hit>()
        val focusables = mutableListOf<ChecklistItem>()
        var contentHeight = 0
        var actions: List<CardAction> = emptyList()

        if (card == null) {
            centered(c, W, "A halten und sprechen", 96, bold = true)
            centered(c, W, "oder Text senden", 116, bold = false)
            centered(c, W, nav.info, 140, bold = false)
        } else {
            val top = HEADER; val bottom = H - FOOTER
            val rows = rows(card, view, Geometry(W, PAD), focusables)
            var y = top + 6 - view.scroll
            c.withClip(0, top, W, bottom - top) {
                for (r in rows) {
                    if (y + r.advance > top - 40 && y < bottom + 40) r.draw(c, y)
                    if (r.focus != null && y + 20 > top && y < bottom) hits += Hit(PAD - 2, y, W - 2 * PAD + 4, 20, focus = r.focus)
                    y += r.advance
                }
            }
            contentHeight = y + view.scroll - top

            // Kopfzeile
            c.fillRect(0, 0, W, HEADER, Ink.INK)
            val pos = "${nav.index}/${nav.total}"
            val pw = text.width(pos, false)
            c.withClip(28, 0, W - 28 - PAD - pw - 6, HEADER) {
                text.drawRich(c, "*${card.title}*", 28, 4, 1000, Ink.PAPER)
            }
            text.plain(c, pos, W - PAD - pw, 4 + GLYPH_Y, Ink.PAPER)
            c.fillRoundRect(5, 3, 18, 18, 3, Ink.PAPER)
            icon(c, kindTile(card.kind), 6, 4, Ink.INK)

            actions = CardAction.forCard(card, focusables.getOrNull(view.focus), view.pending)
            val open = view.actionsOpen && actions.isNotEmpty()
            if (open) {
                hits.clear() // Overlay ist modal
                overlay400(c, actions, view.actionFocus, hits, W, H, FOOTER)
            }

            // Fußzeile: links Status, rechts Hinweis auf die Aktionen
            c.fillRect(0, H - FOOTER, W, FOOTER, Ink.PAPER)
            c.fillRect(0, H - FOOTER, W, 1, Ink.INK)
            val hint = if (open) HINT_OPEN else if (actions.isNotEmpty()) HINT else ""
            val hw = if (open) 0 else text.width(hint, false)
            c.withClip(0, H - FOOTER, W - (if (hw > 0) hw + 2 * PAD else 0), FOOTER) {
                text.drawRich(c, if (open) hint else footerInfo(nav), PAD, H - FOOTER + 2, 1000, Ink.INK)
            }
            if (hw > 0) text.plain(c, hint, W - PAD - hw, H - FOOTER + 2 + GLYPH_Y, Ink.INK)
        }
        return RenderResult(bmp, hits, focusables, actions, contentHeight, 1, focusables.map { 0 })
    }

    private fun overlay400(c: Canvas1, actions: List<CardAction>, focus: Int, hits: MutableList<Hit>, W: Int, H: Int, FOOTER: Int) {
        val ovX = 24; val ovW = 352; val row = 22; val ovTop = 24; val gap = 6
        val h = ovTop + 2 + actions.size * row + 2
        val x = ovX; val y = H - FOOTER - gap - h
        c.fillRoundRect(x + 2, y + 2, ovW, h, 4, Ink.INK) // Schatten
        c.fillRoundRect(x, y, ovW, h, 4, Ink.PAPER)
        c.strokeRoundRect(x, y, ovW, h, 4, Ink.INK)
        text.drawRich(c, "*Aktionen*", x + 8, y + 3, ovW - 16, Ink.INK)
        c.fillRect(x + 1, y + ovTop - 2, ovW - 2, 1, Ink.INK)
        actions.forEachIndexed { i, a ->
            val ry = y + ovTop + 2 + i * row
            val focused = i == focus
            if (focused) c.fillRoundRect(x + 4, ry, ovW - 8, 20, 4, Ink.INK)
            c.withClip(x + 4, ry, ovW - 8, 20) {
                text.drawRich(c, a.label, x + 10, ry + 1, 1000, if (focused) Ink.PAPER else Ink.INK)
            }
            hits += Hit(x + 4, ry, ovW - 8, 20, action = i)
        }
    }

    // ---------------------------------------------------------------- Profil Brille 576×136

    private fun renderG1(card: Card?, view: ViewState, nav: NavInfo): RenderResult {
        val W = G1.W; val PAD = G1.PAD
        val bmp = Bitmap1(W, G1.H)
        val c = Canvas1(bmp)
        c.clear(Ink.PAPER) // PAPER = dunkel/durchsichtig auf der Brille
        val focusables = mutableListOf<ChecklistItem>()
        val hits = mutableListOf<Hit>()
        var actions: List<CardAction> = emptyList()
        var pageCount = 1
        val focusPages = mutableListOf<Int>()
        val right = nav.recording ?: ""

        if (card == null) {
            header(c, null, "Pocket Concierge", right.ifEmpty { "" })
            centered(c, W, "Keine Karte", G1.CONTENT_TOP + 18, bold = true)
            centered(c, W, "A halten und sprechen", G1.CONTENT_TOP + 40, bold = false)
            footer(c, nav.info, "")
        } else {
            val rows = rows(card, view, Geometry(W, PAD), focusables)
            val pageH = G1.CONTENT_BOTTOM - G1.CONTENT_TOP
            var cursor = 0
            var end = 0
            val placed = ArrayList<Pair<Row, Int>>(rows.size)
            for (r in rows) {
                val start = (cursor / pageH) * pageH
                if (cursor + r.h > start + pageH && cursor > start) cursor = start + pageH
                placed += r to cursor
                if (r.focus != null) focusPages += cursor / pageH
                end = cursor + r.h
                cursor += r.advance
            }
            pageCount = maxOf(1, (end + pageH - 1) / pageH)
            val page = view.page.coerceIn(0, pageCount - 1)

            c.withClip(0, G1.CONTENT_TOP - 1, W, G1.CONTENT_BOTTOM - G1.CONTENT_TOP + 2) {
                for ((r, at) in placed) {
                    if (at / pageH != page) continue
                    val y = G1.CONTENT_TOP + at - page * pageH
                    r.draw(c, y)
                    if (r.focus != null) hits += Hit(PAD - 2, y, W - 2 * PAD + 4, 20, focus = r.focus)
                }
            }

            val pos = buildString {
                if (pageCount > 1) append("S${page + 1}/$pageCount  ")
                append("${nav.index}/${nav.total}")
            }
            header(c, kindTile(card.kind), card.title, right.ifEmpty { pos })

            actions = CardAction.forCard(card, focusables.getOrNull(view.focus), view.pending)
            val open = view.actionsOpen && actions.isNotEmpty()
            if (open) {
                hits.clear()
                overlayG1(c, actions, view.actionFocus, hits)
            }
            footer(c, if (open) HINT_OPEN else footerInfo(nav), if (!open && actions.isNotEmpty()) HINT else "")
        }
        return RenderResult(bmp, hits, focusables, actions, 0, pageCount, focusPages)
    }

    private fun header(c: Canvas1, kindTile: Int?, title: String, right: String) {
        val W = G1.W; val PAD = G1.PAD
        val rw = if (right.isEmpty()) 0 else text.width(right, false)
        val tx = if (kindTile != null) PAD + 16 + 6 else PAD
        if (kindTile != null) icon(c, kindTile, PAD, 1, Ink.INK)
        c.withClip(tx, 0, W - tx - PAD - rw - 8, G1.HEADER_H) {
            text.drawRich(c, "*$title*", tx, 0, 1000, Ink.INK)
        }
        if (rw > 0) text.plain(c, right, W - PAD - rw, GLYPH_Y, Ink.INK)
        c.fillRect(0, G1.HEADER_H, W, 1, Ink.INK)
    }

    private fun footer(c: Canvas1, left: String, right: String) {
        val W = G1.W; val PAD = G1.PAD
        val rw = if (right.isEmpty()) 0 else text.width(right, false)
        c.fillRect(0, G1.FOOTER_Y, W, G1.H - G1.FOOTER_Y, Ink.PAPER)
        c.withClip(0, G1.FOOTER_Y, W - (if (rw > 0) rw + 2 * PAD else 0), G1.H - G1.FOOTER_Y) {
            text.drawRich(c, left, PAD, G1.FOOTER_Y - GLYPH_Y, 1000, Ink.INK)
        }
        if (rw > 0) text.plain(c, right, W - PAD - rw, G1.FOOTER_Y, Ink.INK)
    }

    private fun overlayG1(c: Canvas1, actions: List<CardAction>, focus: Int, hits: MutableList<Hit>) {
        val row = G1.OVERLAY_ROW
        val n = actions.size.coerceAtMost(G1.OVERLAY_MAX)
        val x = G1.PAD + 16
        val w = G1.W - 2 * x
        val h = 2 + n * row + 2
        val y = G1.FOOTER_Y - 2 - h
        c.fillRoundRect(x, y, w, h, 4, Ink.PAPER)
        c.strokeRoundRect(x, y, w, h, 4, Ink.INK)
        // Bei mehr Aktionen als Zeilen: Fenster um den Fokus
        val first = (focus - n + 1).coerceAtLeast(0).coerceAtMost(maxOf(0, actions.size - n))
        for (i in 0 until n) {
            val ai = first + i
            val a = actions[ai]
            val ry = y + 2 + i * row
            val focused = ai == focus
            if (focused) c.fillRoundRect(x + 3, ry, w - 6, row - 1, 3, Ink.INK)
            c.withClip(x + 3, ry, w - 6, row - 1) {
                text.drawRich(c, a.label, x + 10, ry, 1000, if (focused) Ink.PAPER else Ink.INK)
            }
            hits += Hit(x + 3, ry, w - 6, row - 1, action = ai)
        }
    }

    // ---------------------------------------------------------------- Hilfen

    private fun kindTile(kind: String?): Int = kind?.let { KIND_TILE[it] } ?: 1

    private fun footerInfo(nav: NavInfo): String = nav.recording ?: nav.info

    private fun centered(c: Canvas1, W: Int, s: String, y: Int, bold: Boolean) {
        text.plain(c, s, (W - text.width(s, bold)) / 2, y, Ink.INK, bold)
    }

    private fun tile(c: Canvas1, cell: Int, x: Int, y: Int, color: Ink) = c.blit(assets.tiles, cell - 1, x, y, color)

    /** Icon der DSL (Tiles 1–8, mit Rahmen); unbekannte Nummern → Info. */
    private fun icon(c: Canvas1, n: Int?, x: Int, y: Int, color: Ink) =
        tile(c, if (n != null && n in 1..TILE_DSL_MAX) n else 1, x, y, color)

    /** Maße des Brillenprofils (Vorschlag aus docs/kontext/04-grafik.md, im Spike zu prüfen). */
    object G1 {
        const val W = 576
        const val H = 136
        const val PAD = 8
        const val HEADER_H = 18
        const val CONTENT_TOP = 21
        const val CONTENT_BOTTOM = 111
        const val FOOTER_Y = 120
        const val OVERLAY_ROW = 18
        const val OVERLAY_MAX = 5
    }

    companion object {
        const val HINT = "A Aktionen"
        const val HINT_OPEN = "↑↓ wählen · A ok · B zurück"
        const val MAX_ITEMS = 6
        const val TILE_DSL_MAX = 8
        const val TILE_BOX_OPEN = 10
        const val TILE_BOX_DONE = 11
        const val TILE_BOX_PENDING = 12
        val KIND_TILE = mapOf("status" to 4, "result" to 2, "question" to 8, "error" to 3)
    }
}
