package de.pocketconcierge.g1.render

/**
 * 1-Bit-Bild. `true` heißt „Tinte“: im Profil 400×240 schwarz auf weiß (wie Web-UI und Playdate),
 * im Brillenprofil leuchtend auf dunklem, durchsichtigem Grund.
 */
class Bitmap1(val width: Int, val height: Int) {
    val pixels = BooleanArray(width * height)

    operator fun get(x: Int, y: Int): Boolean = pixels[y * width + x]

    fun contentEquals(other: Bitmap1): Boolean =
        width == other.width && height == other.height && pixels.contentEquals(other.pixels)

    fun contentHash(): Int = 31 * (31 * width + height) + pixels.contentHashCode()

    /** Textdarstellung für Golden-Tests: '#' = Tinte, '.' = leer. */
    fun toAscii(): String = buildString {
        for (y in 0 until height) {
            for (x in 0 until width) append(if (this@Bitmap1[x, y]) '#' else '.')
            append('\n')
        }
    }
}

/** Farben in Kartenbegriffen: INK = Vordergrund (Referenz: #000), PAPER = Grund (Referenz: #fff). */
enum class Ink { INK, PAPER }

/**
 * Kleines Zeichenwerkzeug für 1-Bit-Bilder mit rechteckigem Clipping. Bildet die Canvas-Aufrufe des
 * Referenz-Renderers nach, inklusive Schwellwert: gerundete Formen setzen ein Pixel, wenn seine Mitte
 * innerhalb der Form liegt (entspricht dem Schwellwert der Web-UI bis auf einzelne Eckpixel).
 */
class Canvas1(val bitmap: Bitmap1) {
    private data class Clip(val x0: Int, val y0: Int, val x1: Int, val y1: Int)

    private val clips = ArrayDeque<Clip>()
    private var clip = Clip(0, 0, bitmap.width, bitmap.height)

    val width get() = bitmap.width
    val height get() = bitmap.height

    fun save() { clips.addLast(clip) }

    fun restore() { clip = clips.removeLast() }

    /** Schneidet den aktuellen Bereich mit dem Rechteck (wie ctx.rect + ctx.clip). */
    fun clipRect(x: Int, y: Int, w: Int, h: Int) {
        clip = Clip(maxOf(clip.x0, x), maxOf(clip.y0, y), minOf(clip.x1, x + w), minOf(clip.y1, y + h))
    }

    inline fun withClip(x: Int, y: Int, w: Int, h: Int, block: () -> Unit) {
        save()
        clipRect(x, y, w, h)
        try { block() } finally { restore() }
    }

    fun set(x: Int, y: Int, color: Ink) {
        if (x < clip.x0 || y < clip.y0 || x >= clip.x1 || y >= clip.y1) return
        bitmap.pixels[y * bitmap.width + x] = color == Ink.INK
    }

    fun fillRect(x: Int, y: Int, w: Int, h: Int, color: Ink) {
        val x0 = maxOf(x, clip.x0); val x1 = minOf(x + w, clip.x1)
        val y0 = maxOf(y, clip.y0); val y1 = minOf(y + h, clip.y1)
        val v = color == Ink.INK
        for (yy in y0 until y1) {
            val row = yy * bitmap.width
            for (xx in x0 until x1) bitmap.pixels[row + xx] = v
        }
    }

    fun clear(color: Ink) {
        java.util.Arrays.fill(bitmap.pixels, color == Ink.INK)
    }

    /** Rahmen 1 px innen an der Kante des Rechtecks (wie strokeRect(x+0.5, y+0.5, w-1, h-1)). */
    fun strokeRect(x: Int, y: Int, w: Int, h: Int, color: Ink) {
        fillRect(x, y, w, 1, color)
        fillRect(x, y + h - 1, w, 1, color)
        fillRect(x, y, 1, h, color)
        fillRect(x + w - 1, y, 1, h, color)
    }

    /** Gefülltes Rechteck mit runden Ecken (Radius r), Pixel gesetzt, wenn seine Mitte in der Form liegt. */
    fun fillRoundRect(x: Int, y: Int, w: Int, h: Int, r: Int, color: Ink) {
        for (yy in y until y + h) {
            for (xx in x until x + w) {
                if (insideRound(xx + 0.5, yy + 0.5, x.toDouble(), y.toDouble(), w.toDouble(), h.toDouble(), r.toDouble())) {
                    set(xx, yy, color)
                }
            }
        }
    }

    /** Rahmen 1 px mit runden Ecken innen am Rand (wie stroke von roundRect(x+0.5, y+0.5, w-1, h-1, r)). */
    fun strokeRoundRect(x: Int, y: Int, w: Int, h: Int, r: Int, color: Ink) {
        val ox = x.toDouble(); val oy = y.toDouble()
        for (yy in y until y + h) {
            for (xx in x until x + w) {
                val px = xx + 0.5; val py = yy + 0.5
                val outer = insideRound(px, py, ox, oy, w.toDouble(), h.toDouble(), r.toDouble())
                val inner = insideRound(px, py, ox + 1, oy + 1, w - 2.0, h - 2.0, maxOf(0.0, r - 1.0))
                if (outer && !inner) set(xx, yy, color)
            }
        }
    }

    private fun insideRound(px: Double, py: Double, x: Double, y: Double, w: Double, h: Double, r: Double): Boolean {
        if (px < x || py < y || px > x + w || py > y + h) return false
        val cx = when {
            px < x + r -> x + r
            px > x + w - r -> x + w - r
            else -> return true
        }
        val cy = when {
            py < y + r -> y + r
            py > y + h - r -> y + h - r
            else -> return true
        }
        val dx = px - cx; val dy = py - cy
        return dx * dx + dy * dy <= r * r
    }

    /** Kopiert die gesetzten Pixel einer Zelle (0-basiert) in der Farbe color; width begrenzt die Breite. */
    fun blit(sheet: MaskSheet, index: Int, x: Int, y: Int, color: Ink, width: Int = sheet.cellW) {
        if (index < 0) return
        val sx = (index % sheet.cols) * sheet.cellW
        val sy = (index / sheet.cols) * sheet.cellH
        if (sy + sheet.cellH > sheet.height) return
        val w = minOf(sheet.cellW, width)
        for (dy in 0 until sheet.cellH) {
            for (dx in 0 until w) {
                if (sheet.isSet(sx + dx, sy + dy)) set(x + dx, y + dy, color)
            }
        }
    }
}
