package de.pocketconcierge.g1.tiles

import de.pocketconcierge.g1.render.PngMask
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.text.Normalizer

/**
 * Tilemap `pocket` (Vertrag tiles-1 § 1 im Server-Repo): Bildtabelle aus 8×16-Zellen und `pocket.json`.
 * Zell-ID n ≥ 1 = Zelle (n − 1) von links oben, zeilenweise; 0 = leer. Keine Zell-IDs im Code: alles kommt aus der JSON.
 */
class Tilemap(
    val columns: Int,
    val rows: Int,
    val cellW: Int,
    val cellH: Int,
    private val image: PngMask.Image,
    /** Zeichen in der Reihenfolge der Schrift (Codepunkte). */
    val chars: IntArray,
    /** Schrift → Zell-ID des ersten Zeichens (`regular`, `bold`). */
    val fonts: Map<String, Int>,
    /** Glyph-Name → Zeilen von Zell-IDs. */
    val glyphs: Map<String, List<List<Int>>>,
) {
    private val replacement = chars.indexOf(0xFFFD).coerceAtLeast(0)

    /** Ist das Pixel (px, py) der Zelle n gesetzt (Tinte)? Zelle 0 und unbekannte Zellen sind leer. */
    fun ink(n: Int, px: Int, py: Int): Boolean {
        if (n <= 0 || n > columns * rows) return false
        val x = ((n - 1) % columns) * cellW + px
        val y = ((n - 1) / columns) * cellH + py
        if (x >= image.width || y >= image.height) return false
        return image.mask[y * image.width + x]
    }

    /** Zell-IDs für einen Text (ein Zeichen = eine Zelle). Fehlende Zeichen: Grundbuchstabe (NFD), sonst U+FFFD. */
    fun text(s: String, bold: Boolean = false): IntArray {
        val base = fonts[if (bold) "bold" else "regular"] ?: fonts["regular"] ?: 0
        val cps = s.codePoints().toArray()
        return IntArray(cps.size) { i -> base + indexOf(cps[i]) }
    }

    private fun indexOf(cp: Int): Int {
        val i = chars.indexOf(cp)
        if (i >= 0) return i
        val plain = Normalizer.normalize(String(Character.toChars(cp)), Normalizer.Form.NFD).codePointAt(0)
        val j = chars.indexOf(plain)
        return if (j >= 0) j else replacement
    }

    /** Zeichen einer Zell-ID (Textmodus), sonst null. Wertet nur die Zell-ID aus, nicht den Stil. */
    fun charOf(id: Int): String? {
        val n = id and 0x0FFF
        if (n == 0) return " "
        for (base in listOfNotNull(fonts["regular"], fonts["bold"])) {
            val i = n - base
            if (i >= 0 && i < chars.size) return String(Character.toChars(chars[i]))
        }
        return null
    }

    /** Erste Zelle eines Glyphs oder 0. */
    fun glyph(name: String): Int = glyphs[name]?.firstOrNull()?.firstOrNull() ?: 0

    companion object {
        const val JSON_PATH = "tilemap/pocket.json"

        /** Lädt `tilemap/pocket.json` und das darin genannte Bild über [read] (Asset-Pfad → Bytes). */
        fun load(read: (String) -> ByteArray): Tilemap {
            val o = Json.parseToJsonElement(read(JSON_PATH).toString(Charsets.UTF_8)) as JsonObject
            val imageName = (o["image"] as? JsonPrimitive)?.contentOrNull ?: "pocket-table-8-16.png"
            return parse(o, PngMask.decode(read("tilemap/$imageName")))
        }

        fun parse(o: JsonObject, image: PngMask.Image): Tilemap {
            fun int(k: String) = (o[k] as? JsonPrimitive)?.intOrNull
            val cell = (o["cell"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.intOrNull }.orEmpty()
            val cw = cell.getOrNull(0) ?: 8
            val ch = cell.getOrNull(1) ?: 16
            val chars = ((o["chars"] as? JsonPrimitive)?.contentOrNull ?: "").codePoints().toArray()
            val fonts = (o["fonts"] as? JsonObject).orEmpty()
                .mapNotNull { (k, v) -> (v as? JsonPrimitive)?.intOrNull?.let { k to it } }.toMap()
            val glyphs = (o["glyphs"] as? JsonObject).orEmpty().mapValues { (_, v) ->
                (v as? JsonArray).orEmpty().map { row -> (row as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.intOrNull } }
            }
            return Tilemap(
                columns = int("columns") ?: (image.width / cw),
                rows = int("rows") ?: (image.height / ch),
                cellW = cw, cellH = ch, image = image, chars = chars, fonts = fonts, glyphs = glyphs,
            )
        }
    }
}
