package de.pocketconcierge.g1.render

import java.text.Normalizer

/** Bildtabelle im Playdate-Format: Zellen cw×ch, Zelle n (0-basiert) von links nach rechts, oben nach unten. */
class MaskSheet(val width: Int, val height: Int, val cellW: Int, val cellH: Int, val mask: BooleanArray) {
    val cols: Int = width / cellW

    init {
        require(width >= cellW && height >= cellH) { "Bildtabelle kleiner als eine Zelle" }
    }

    fun isSet(x: Int, y: Int): Boolean = mask[y * width + x]

    companion object {
        fun fromPng(bytes: ByteArray, cellW: Int, cellH: Int): MaskSheet {
            val img = PngMask.decode(bytes)
            return MaskSheet(img.width, img.height, cellW, cellH, img.mask)
        }
    }
}

/**
 * Bitmapschrift im Playdate-Format (.fnt + Bildtabelle). Je Zeile „Zeichen<Tab>Breite“ in Zellreihenfolge,
 * `space` = Leerzeichen, `U+XXXX` = Codepunkt, `tracking=N` = Zusatzabstand, `--` = Kommentar.
 */
class BitmapFont(
    val glyphs: Map<Int, Int>,
    val widths: List<Int>,
    val tracking: Int,
    val sheet: MaskSheet,
) {
    val fallback: Int? = glyphs[0xFFFD] ?: glyphs['?'.code]

    /** Glyph-Index: Zeichen, sonst Grundbuchstabe ohne Akzent (NFD), sonst Ersatz-Glyph. */
    fun glyphOf(codePoint: Int): Int? {
        glyphs[codePoint]?.let { return it }
        val s = String(Character.toChars(codePoint))
        val nfd = Normalizer.normalize(s, Normalizer.Form.NFD)
        val plain = nfd.codePointAt(0)
        if (plain != codePoint) glyphs[plain]?.let { return it }
        return fallback
    }

    fun advance(codePoint: Int): Int {
        val i = glyphOf(codePoint)
        return (if (i == null) 8 else widths[i]) + tracking
    }

    fun measure(s: String): Int {
        var w = 0
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            w += advance(cp)
            i += Character.charCount(cp)
        }
        return w
    }

    companion object {
        private val TRACKING = Regex("^tracking\\s*=\\s*(-?\\d+)$")
        private val SETTING = Regex("^[A-Za-z]+\\s*=.*")
        private val ENTRY = Regex("^(\\S+)\\s+(-?\\d+)$")
        private val CODEPOINT = Regex("^U\\+[0-9A-Fa-f]{1,6}$")

        fun parse(fnt: String, sheet: MaskSheet): BitmapFont {
            val map = HashMap<Int, Int>()
            val widths = ArrayList<Int>()
            var tracking = 0
            for (raw in fnt.split('\n')) {
                val s = raw.trim()
                if (s.isEmpty() || s.startsWith("--")) continue
                TRACKING.find(s)?.let { tracking = it.groupValues[1].toInt(); continue }
                if (SETTING.matches(s)) continue
                val m = ENTRY.find(s) ?: continue
                val token = m.groupValues[1]
                val cp = when {
                    token == "space" -> ' '.code
                    CODEPOINT.matches(token) -> token.substring(2).toInt(16)
                    token.codePointCount(0, token.length) == 1 -> token.codePointAt(0)
                    else -> continue // Kerning-Paar: nicht genutzt (Monospace)
                }
                if (!map.containsKey(cp)) map[cp] = widths.size
                widths.add(m.groupValues[2].toInt())
            }
            require(widths.isNotEmpty()) { "Schrift ohne Zeichen" }
            return BitmapFont(map, widths, tracking, sheet)
        }
    }
}

/** Tileset `std` und Schrift `pocket-8x16` normal und fett, wie im Server-Repo unter assets/. */
class RenderAssets(val tiles: MaskSheet, val regular: BitmapFont, val bold: BitmapFont) {

    fun font(bold: Boolean): BitmapFont = if (bold) this.bold else regular

    companion object {
        const val TILES = "tilemap/std-table-16-16.png"
        const val REGULAR = "fonts/pocket-8x16"
        const val BOLD = "fonts/pocket-8x16-bold"

        /** read: liest eine Datei relativ zum Asset-Ordner (Android-Assets oder vendor/ in Tests). */
        fun load(read: (String) -> ByteArray): RenderAssets {
            val tiles = MaskSheet.fromPng(read(TILES), 16, 16)
            fun font(name: String) = BitmapFont.parse(
                read("$name.fnt").toString(Charsets.UTF_8),
                MaskSheet.fromPng(read("$name-table-8-16.png"), 8, 16),
            )
            return RenderAssets(tiles, font(REGULAR), font(BOLD))
        }
    }
}
