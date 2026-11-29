package de.pocketconcierge.g1.render

/**
 * Text mit `*fett*` und `_kursiv_` (unterstrichen) in der Bitmapschrift, Umbruch nach Wörtern.
 * Verhalten wie drawRich() in server/web/render.js.
 */
class RichText(private val assets: RenderAssets) {

    data class Run(val s: String, val bold: Boolean, val italic: Boolean)
    data class Placed(val s: String, val bold: Boolean, val italic: Boolean, val x: Int, val width: Int)

    fun width(text: String, bold: Boolean): Int = assets.font(bold).measure(clean(text))

    /** Zerlegt Text in Zeilen; x der Wörter relativ zum Zeilenanfang. Immer mindestens eine Zeile. */
    fun wrap(text: String, width: Int): List<List<Placed>> {
        val lines = mutableListOf(mutableListOf<Placed>())
        var cx = 0
        for (run in runs(clean(text))) {
            for (part in splitSpaces(run.s)) {
                val f = assets.font(run.bold)
                val ww = f.measure(part)
                if (part.isBlank()) {
                    if (cx > 0) cx += ww
                    continue
                }
                if (cx + ww > width && cx > 0) {
                    cx = 0
                    lines += mutableListOf<Placed>()
                }
                lines.last() += Placed(part, run.bold, run.italic, cx, ww)
                cx += ww
            }
        }
        return lines
    }

    fun drawLine(c: Canvas1, line: List<Placed>, x: Int, y: Int, color: Ink, strike: Boolean = false) {
        for (p in line) {
            drawText(c, assets.font(p.bold), p.s, x + p.x, y + GLYPH_Y, color)
            if (p.italic) c.fillRect(x + p.x, y + UNDERLINE_Y, p.width, 1, color)
            if (strike) c.fillRect(x + p.x, y + STRIKE_Y, p.width, 1, color)
        }
    }

    /** Zeichnet umbrochenen Text ab Zeilenoberkante y; Rückgabe: Zahl der Zeilen. */
    fun drawRich(
        c: Canvas1, text: String, x: Int, y: Int, w: Int, color: Ink,
        strike: Boolean = false, lineHeight: Int = LINE,
    ): Int {
        val lines = wrap(text, w)
        lines.forEachIndexed { i, line -> drawLine(c, line, x, y + i * lineHeight, color, strike) }
        return lines.size
    }

    /** Einfache Textzeile ohne Format; y = Oberkante der Glyphe. */
    fun plain(c: Canvas1, text: String, x: Int, y: Int, color: Ink, bold: Boolean = false) {
        drawText(c, assets.font(bold), clean(text), x, y, color)
    }

    private fun drawText(c: Canvas1, f: BitmapFont, s: String, x: Int, y: Int, color: Ink): Int {
        var cx = x
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            i += Character.charCount(cp)
            val g = f.glyphOf(cp)
            val w = if (g == null) 8 else f.widths[g]
            if (g != null && cp != ' '.code) c.blit(f.sheet, g, cx, y, color, w)
            cx += w + f.tracking
        }
        return cx
    }

    companion object {
        const val LINE = 18
        const val GLYPH_Y = 1
        const val STRIKE_Y = 9
        const val UNDERLINE_Y = 14

        private val SPACES = Regex("[\\t\\u00a0\\u2007\\u202f]")
        private val INVISIBLE = Regex("[\\u0000-\\u001f\\u007f-\\u009f\\u200b-\\u200d\\u2060\\ufe0e\\ufe0f]")

        /** Tab und geschützte Leerzeichen → Leerzeichen, Steuer- und unsichtbare Zeichen entfallen. */
        fun clean(s: String): String = s.replace(SPACES, " ").replace(INVISIBLE, "")

        fun runs(text: String): List<Run> {
            val out = mutableListOf<Run>()
            var bold = false
            var italic = false
            val buf = StringBuilder()
            for (ch in text) {
                if (ch == '*' || ch == '_') {
                    if (buf.isNotEmpty()) out += Run(buf.toString(), bold, italic)
                    buf.clear()
                    if (ch == '*') bold = !bold else italic = !italic
                } else buf.append(ch)
            }
            if (buf.isNotEmpty()) out += Run(buf.toString(), bold, italic)
            return out
        }

        /** Wie split(/( +)/): Wörter und Leerzeichenfolgen abwechselnd, ohne leere Teile. */
        fun splitSpaces(s: String): List<String> {
            val out = mutableListOf<String>()
            var i = 0
            while (i < s.length) {
                val space = s[i] == ' '
                var j = i
                while (j < s.length && (s[j] == ' ') == space) j++
                out += s.substring(i, j)
                i = j
            }
            return out
        }
    }
}
