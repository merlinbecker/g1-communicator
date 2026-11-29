package de.pocketconcierge.g1.render

import java.io.ByteArrayOutputStream
import java.util.zip.Inflater

/**
 * Liest ein PNG und schwellt es auf eine 1-Bit-Maske (true = gesetzt), wie der Referenz-Renderer:
 * gesetzt ist ein Pixel, wenn es deckend (Alpha >= 128) und dunkel (Helligkeit < 128) ist.
 *
 * Bewusst ohne Android-API, damit Renderer und Tests auf der JVM gleich laufen.
 * Unterstützt Farbtypen 0, 2, 3, 4, 6 mit 1–16 Bit, ohne Interlacing (das Asset-Format nutzt keins).
 */
object PngMask {

    class Image(val width: Int, val height: Int, val mask: BooleanArray)

    fun decode(bytes: ByteArray): Image {
        require(bytes.size > 8 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte()) { "kein PNG" }
        var pos = 8
        var width = 0
        var height = 0
        var bitDepth = 0
        var colorType = 0
        var interlace = 0
        var palette = ByteArray(0)
        var trns = ByteArray(0)
        val idat = ByteArrayOutputStream()
        while (pos + 8 <= bytes.size) {
            val len = readInt(bytes, pos)
            val type = String(bytes, pos + 4, 4, Charsets.US_ASCII)
            val data = pos + 8
            require(len >= 0 && data + len <= bytes.size) { "PNG abgeschnitten" }
            when (type) {
                "IHDR" -> {
                    width = readInt(bytes, data)
                    height = readInt(bytes, data + 4)
                    bitDepth = bytes[data + 8].toInt() and 0xff
                    colorType = bytes[data + 9].toInt() and 0xff
                    interlace = bytes[data + 12].toInt() and 0xff
                }
                "PLTE" -> palette = bytes.copyOfRange(data, data + len)
                "tRNS" -> trns = bytes.copyOfRange(data, data + len)
                "IDAT" -> idat.write(bytes, data, len)
                "IEND" -> break
            }
            pos = data + len + 4
        }
        require(width > 0 && height > 0) { "PNG ohne IHDR" }
        require(interlace == 0) { "PNG mit Interlacing nicht unterstützt" }
        val channels = when (colorType) {
            0 -> 1; 2 -> 3; 3 -> 1; 4 -> 2; 6 -> 4
            else -> error("PNG-Farbtyp $colorType nicht unterstützt")
        }
        val bitsPerPixel = channels * bitDepth
        val stride = (width * bitsPerPixel + 7) / 8
        val bpp = maxOf(1, bitsPerPixel / 8)
        val raw = inflate(idat.toByteArray(), (stride + 1) * height)
        val pixels = unfilter(raw, stride, height, bpp)
        val maxValue = (1 shl bitDepth) - 1

        fun sample(row: Int, index: Int): Int {
            // index = Kanal-Nummer innerhalb der Zeile
            val base = row * stride
            return when (bitDepth) {
                16 -> ((pixels[base + index * 2].toInt() and 0xff) shl 8) or (pixels[base + index * 2 + 1].toInt() and 0xff)
                8 -> pixels[base + index].toInt() and 0xff
                else -> {
                    val bit = index * bitDepth
                    val b = pixels[base + bit / 8].toInt() and 0xff
                    (b shr (8 - bitDepth - bit % 8)) and maxValue
                }
            }
        }

        fun to8(v: Int): Int = if (bitDepth == 8) v else if (bitDepth == 16) v shr 8 else v * 255 / maxValue

        val mask = BooleanArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                var r: Int
                var g: Int
                var b: Int
                var a = 255
                when (colorType) {
                    0 -> {
                        val v = sample(y, x)
                        r = to8(v); g = r; b = r
                        if (trns.size >= 2 && v == (((trns[0].toInt() and 0xff) shl 8) or (trns[1].toInt() and 0xff))) a = 0
                    }
                    2 -> { r = to8(sample(y, x * 3)); g = to8(sample(y, x * 3 + 1)); b = to8(sample(y, x * 3 + 2)) }
                    3 -> {
                        val i = sample(y, x)
                        r = palette.getOrElse(i * 3) { 0 }.toInt() and 0xff
                        g = palette.getOrElse(i * 3 + 1) { 0 }.toInt() and 0xff
                        b = palette.getOrElse(i * 3 + 2) { 0 }.toInt() and 0xff
                        if (i < trns.size) a = trns[i].toInt() and 0xff
                    }
                    4 -> { r = to8(sample(y, x * 2)); g = r; b = r; a = to8(sample(y, x * 2 + 1)) }
                    else -> {
                        r = to8(sample(y, x * 4)); g = to8(sample(y, x * 4 + 1)); b = to8(sample(y, x * 4 + 2))
                        a = to8(sample(y, x * 4 + 3))
                    }
                }
                mask[y * width + x] = a >= 128 && r * 0.299 + g * 0.587 + b * 0.114 < 128
            }
        }
        return Image(width, height, mask)
    }

    private fun readInt(b: ByteArray, p: Int): Int =
        ((b[p].toInt() and 0xff) shl 24) or ((b[p + 1].toInt() and 0xff) shl 16) or
            ((b[p + 2].toInt() and 0xff) shl 8) or (b[p + 3].toInt() and 0xff)

    private fun inflate(data: ByteArray, expected: Int): ByteArray {
        val inflater = Inflater()
        inflater.setInput(data)
        val out = ByteArray(expected)
        var n = 0
        while (n < expected && !inflater.finished()) {
            val r = inflater.inflate(out, n, expected - n)
            if (r == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
            n += r
        }
        inflater.end()
        require(n == expected) { "PNG-Daten unvollständig ($n von $expected)" }
        return out
    }

    private fun unfilter(raw: ByteArray, stride: Int, height: Int, bpp: Int): ByteArray {
        val out = ByteArray(stride * height)
        for (y in 0 until height) {
            val filter = raw[y * (stride + 1)].toInt() and 0xff
            val src = y * (stride + 1) + 1
            val dst = y * stride
            for (i in 0 until stride) {
                val x = raw[src + i].toInt() and 0xff
                val a = if (i >= bpp) out[dst + i - bpp].toInt() and 0xff else 0
                val b = if (y > 0) out[dst - stride + i].toInt() and 0xff else 0
                val c = if (y > 0 && i >= bpp) out[dst - stride + i - bpp].toInt() and 0xff else 0
                val v = when (filter) {
                    0 -> x
                    1 -> x + a
                    2 -> x + b
                    3 -> x + (a + b) / 2
                    4 -> x + paeth(a, b, c)
                    else -> error("PNG-Filter $filter unbekannt")
                }
                out[dst + i] = v.toByte()
            }
        }
        return out
    }

    private fun paeth(a: Int, b: Int, c: Int): Int {
        val p = a + b - c
        val pa = kotlin.math.abs(p - a)
        val pb = kotlin.math.abs(p - b)
        val pc = kotlin.math.abs(p - c)
        return if (pa <= pb && pa <= pc) a else if (pb <= pc) b else c
    }
}
