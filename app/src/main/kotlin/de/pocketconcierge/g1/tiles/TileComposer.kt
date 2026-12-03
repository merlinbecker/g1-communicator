package de.pocketconcierge.g1.tiles

import de.pocketconcierge.g1.render.Bitmap1

/**
 * Kartenprofil für Tile-Raster (Vertrag § 4). [G1] ist das Brillenprofil `g1-576x136`; der Server hat es noch nicht
 * auf main, die Werte stammen aus dem Auftrag (Annahme in specs/002-tiles-kopf-controller/spec.md).
 */
data class TileProfile(
    val name: String,
    val width: Int,
    val height: Int,
    val cols: Int,
    val rows: Int,
    val offsetX: Int,
    val offsetY: Int,
    /** Fensterfläche in Zellen. */
    val winX: Int,
    val winY: Int,
    val winW: Int,
    val winH: Int,
    val cellW: Int = 8,
    val cellH: Int = 16,
) {
    companion object {
        /** Brille: 72 × 8 Zellen à 8×16 = 576×128, Versatz (0, 4) → 4 px Rand oben und unten im Bild 576×136. */
        val G1 = TileProfile("g1-576x136", 576, 136, 72, 8, 0, 4, 0, 0, 72, 8)
    }
}

/** Lage eines Rasters auf dem Bildschirm (in Zellen) und Scrollgrenzen. */
data class Placement(val x: Int, val y: Int, val visible: Int, val fixTop: Int, val fixBottom: Int, val maxScroll: Int) {
    /** Zeilen, die sich beim Blättern bewegen. */
    val page: Int get() = (visible - fixTop - fixBottom).coerceAtLeast(1)
}

/** Fokus und Scrollstand des aktiven Rasters. */
data class TileCursor(val focus: Int = 0, val scroll: Int = 0)

/** Was gezeichnet wird: Basis (Tageskarte) und ggf. ein Fenster darüber; Fokus und Scrollen gelten für das aktive Raster. */
data class TileView(
    val base: TileRaster?,
    val window: TileRaster? = null,
    val cursor: TileCursor = TileCursor(),
    /** Scrollstand der Basis, solange ein Fenster offen ist. */
    val baseScroll: Int = 0,
    val basePending: List<PendingCell> = emptyList(),
    val windowPending: List<PendingCell> = emptyList(),
    /** Eigener Text ins Statusfeld `st` (null = Feld unverändert). */
    val status: String? = null,
)

/**
 * Lage, Scrollen und Zusammensetzen der Tile-Raster nach server/web/tiles.js, für ein Profil mit Seiten:
 * Ist ein Raster (auch die Basis) höher als die sichtbaren Zeilen, scrollt es; Zeilen aus `fix` bleiben stehen.
 *
 * Polarität: Im Ergebnis heißt `true` Tinte (Pixel der Zelle gesetzt, Stil 0) und leuchtet auf der Brille. Bit 12
 * (invertiert) tauscht Tinte und Papier. Papier und Rand sind `false` (dunkel bzw. durchsichtig).
 */
class TileComposer(private val tilemap: Tilemap, val profile: TileProfile = TileProfile.G1) {

    // ------------------------------------------------------------ Lage

    fun place(r: TileRaster, base: Boolean): Placement {
        val p = profile
        if (base) return scrolling(r, 0, 0, p.rows)
        val x = (p.winX + (p.winW - r.w) / 2).coerceAtLeast(0)
        if (r.h <= p.winH) return Placement(x, p.winY + (p.winH - r.h) / 2, r.h, 0, 0, 0)
        return scrolling(r, x, p.winY, p.winH)
    }

    private fun scrolling(r: TileRaster, x: Int, y: Int, vis: Int): Placement {
        if (r.h <= vis) return Placement(x, y, r.h, 0, 0, 0)
        val fixTop = r.fixTop.coerceIn(0, vis - 1)
        val fixBottom = r.fixBottom.coerceIn(0, vis - 1 - fixTop)
        val mid = vis - fixTop - fixBottom
        return Placement(x, y, vis, fixTop, fixBottom, (r.h - fixTop - fixBottom - mid).coerceAtLeast(0))
    }

    /** Rasterzeilen in Bildschirmreihenfolge. */
    fun rowsOf(r: TileRaster, pl: Placement, scroll: Int): List<Int> {
        if (pl.maxScroll == 0) return (0 until minOf(r.h, pl.visible)).toList()
        val s = scroll.coerceIn(0, pl.maxScroll)
        val out = ArrayList<Int>(pl.visible)
        for (i in 0 until pl.fixTop) out += i
        for (i in 0 until pl.page) out += pl.fixTop + s + i
        for (i in pl.fixBottom downTo 1) out += r.h - i
        return out
    }

    fun pageCount(r: TileRaster, base: Boolean): Int {
        val pl = place(r, base)
        return if (pl.maxScroll == 0) 1 else (pl.maxScroll + pl.page - 1) / pl.page + 1
    }

    fun pageOf(r: TileRaster, base: Boolean, scroll: Int): Int {
        val pl = place(r, base)
        if (pl.maxScroll == 0) return 0
        val s = scroll.coerceIn(0, pl.maxScroll)
        return if (s >= pl.maxScroll) pageCount(r, base) - 1 else s / pl.page
    }

    /** Scrollstand, bei dem Fokusziel [i] sichtbar ist. */
    fun reveal(r: TileRaster, base: Boolean, i: Int, scroll: Int): Int {
        val pl = place(r, base)
        var s = scroll.coerceIn(0, pl.maxScroll)
        val f = r.targets.getOrNull(i) ?: return s
        if (pl.maxScroll == 0 || f.y < pl.fixTop || f.y >= r.h - pl.fixBottom) return s
        if (f.y < pl.fixTop + s) s = f.y - pl.fixTop
        else if (f.y >= pl.fixTop + s + pl.page) s = f.y - pl.fixTop - pl.page + 1
        return s.coerceIn(0, pl.maxScroll)
    }

    fun isShown(r: TileRaster, base: Boolean, c: TileCursor): Boolean {
        val f = r.targets.getOrNull(c.focus) ?: return false
        return f.y in rowsOf(r, place(r, base), c.scroll)
    }

    /**
     * ↑↓ bzw. Tipp: zum nächsten Fokusziel (Seite folgt); ohne Fokusziele seitenweise blättern.
     * Läuft nicht um, damit man am Ende einer langen Karte nicht unbemerkt nach oben springt.
     */
    fun step(r: TileRaster, base: Boolean, c: TileCursor, d: Int): TileCursor {
        val n = r.targets.size
        if (n == 0) return page(r, base, c, d)
        val next = (c.focus + d).coerceIn(0, n - 1)
        if (next == c.focus) {
            // am Ende der Ziele: Rest der Karte zeigen
            val paged = page(r, base, c, d)
            return if (paged.scroll != c.scroll) c.copy(scroll = paged.scroll) else c
        }
        return TileCursor(next, reveal(r, base, next, c.scroll))
    }

    /** ←→: eine Seite weiter bzw. zurück; der Fokus springt auf das erste (bzw. letzte) sichtbare Ziel. */
    fun page(r: TileRaster, base: Boolean, c: TileCursor, d: Int): TileCursor {
        val pl = place(r, base)
        if (pl.maxScroll == 0) return c
        val s = (c.scroll + d * pl.page).coerceIn(0, pl.maxScroll)
        if (s == c.scroll) return c
        val rows = rowsOf(r, pl, s)
        val shown = r.targets.indices.filter { r.targets[it].y in rows }
        val keep = c.focus in r.targets.indices && r.targets[c.focus].y in rows
        val focus = when {
            keep || shown.isEmpty() -> c.focus
            d > 0 -> shown.first()
            else -> shown.last()
        }
        return TileCursor(focus, s)
    }

    // ------------------------------------------------------------ Zeichnen

    /** Raster mit lokalem Zustand: Vormerkung, Statustext ins Feld `st`, Fokus per XOR auf Bit 12. */
    fun prepare(r: TileRaster, pending: List<PendingCell>, status: String?, focus: Int): IntArray {
        val t = r.t.copyOf()
        for (c in pending) if (c.x in 0 until r.w && c.y in 0 until r.h) t[c.y * r.w + c.x] = c.id and 0x7FFF
        val st = r.status
        if (st != null && status != null && st.y in 0 until r.h && st.x in 0 until r.w) {
            val n = minOf(st.n, r.w - st.x)
            val ids = tilemap.text(fit(status, n))
            val space = tilemap.text(" ")[0]
            for (i in 0 until n) {
                val k = st.y * r.w + st.x + i
                t[k] = (t[k] and 0x7000) or (if (i < ids.size) ids[i] else space)
            }
        }
        r.targets.getOrNull(focus)?.let { f ->
            if (f.y in 0 until r.h) for (x in maxOf(0, f.x) until minOf(r.w, f.x + f.w)) t[f.y * r.w + x] = t[f.y * r.w + x] xor 0x1000
        }
        return t
    }

    /** Setzt das Bild zusammen: Bildgröße des Profils, Rand = Papier. */
    fun compose(v: TileView): Bitmap1 {
        val out = Bitmap1(profile.width, profile.height)
        val win = v.window
        v.base?.let { b ->
            val pl = place(b, true)
            val scroll = if (win == null) v.cursor.scroll else v.baseScroll
            val t = prepare(b, v.basePending, v.status, if (win == null) v.cursor.focus else -1)
            draw(out, b, t, pl, rowsOf(b, pl, scroll))
        }
        if (win != null) {
            val pl = place(win, false)
            val t = prepare(win, v.windowPending, v.status, v.cursor.focus)
            draw(out, win, t, pl, rowsOf(win, pl, v.cursor.scroll))
        }
        return out
    }

    private fun draw(out: Bitmap1, r: TileRaster, t: IntArray, pl: Placement, rows: List<Int>) {
        val p = profile
        rows.forEachIndexed { i, ry ->
            val dy = p.offsetY + (pl.y + i) * p.cellH
            for (x in 0 until r.w) {
                val dx = p.offsetX + (pl.x + x) * p.cellW
                if (dx < 0 || dy < 0 || dx >= p.width || dy >= p.height) continue
                cell(out, t[ry * r.w + x], dx, dy)
            }
        }
    }

    private fun cell(out: Bitmap1, id: Int, dx: Int, dy: Int) {
        val n = id and 0x0FFF
        val inverted = (id shr 12) and 1 == 1
        val p = profile
        for (py in 0 until p.cellH) {
            val y = dy + py
            if (y >= out.height) break
            for (px in 0 until p.cellW) {
                val x = dx + px
                if (x >= out.width) break
                out.pixels[y * out.width + x] = tilemap.ink(n, px, py) != inverted
            }
        }
    }

    /** Textmodus (0x4E): sichtbare Zeilen des aktiven Rasters über die Schrift zurückgelesen, höchstens [max] Zeilen. */
    fun textLines(v: TileView, max: Int = 5): List<String> {
        val base = v.window == null
        val r = v.window ?: v.base ?: return emptyList()
        val pl = place(r, base)
        val t = prepare(r, if (base) v.basePending else v.windowPending, v.status, -1)
        val focusY = r.targets.getOrNull(v.cursor.focus)?.y
        return rowsOf(r, pl, v.cursor.scroll).map { y ->
            val s = buildString { for (x in 0 until r.w) append(tilemap.charOf(t[y * r.w + x]) ?: " ") }.trimEnd()
            if (y == focusY && s.isNotBlank()) "> ${s.trimStart()}" else s
        }.filter { it.isNotBlank() }.take(max)
    }

    companion object {
        /** Auf n Zeichen kürzen, mit „…“ (wie tiles.js). */
        fun fit(s: String, n: Int): String {
            val cps = s.codePoints().toArray()
            if (cps.size <= n) return s
            if (n <= 0) return ""
            return String(cps, 0, n - 1) + "…"
        }
    }
}
