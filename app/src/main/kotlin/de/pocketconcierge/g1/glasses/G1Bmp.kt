package de.pocketconcierge.g1.glasses

import de.pocketconcierge.g1.render.Bitmap1

/**
 * Erzeugt das 1-Bit-BMP für die Brille im Aufbau der Demo-Beispielbilder (EvenDemoApp assets/images/image_2.bmp):
 * BITMAPINFOHEADER, 2-Farben-Palette (0 = weiß, 1 = schwarz), Zeilen von unten nach oben, 72 Byte je Zeile,
 * 2 Füllbytes am Ende (biSizeImage = Pixeldaten + 2) und 2834 Pixel/m.
 *
 * Polarität: Auf der Brille leuchten die Pixel mit Palettenindex 0 (weiß), Index 1 (schwarz) ist durchsichtig.
 * Die Demo-Bilder haben deshalb fast alle Bits gesetzt. „Tinte“ des Renderers wird zu Bit 0.
 * (Annahme aus den Demo-Bildern, im Spike zu bestätigen, siehe docs/spike.md.)
 */
object G1Bmp {
    const val WIDTH = 576
    const val HEIGHT = 136
    const val HEADER_SIZE = 62
    const val ROW_BYTES = WIDTH / 8 // 72, schon durch 4 teilbar
    const val PIXEL_BYTES = ROW_BYTES * HEIGHT // 9792
    const val TRAILER = 2
    const val FILE_SIZE = HEADER_SIZE + PIXEL_BYTES + TRAILER // 9856

    fun encode(bitmap: Bitmap1, inkIsLit: Boolean = true): ByteArray {
        require(bitmap.width == WIDTH && bitmap.height == HEIGHT) { "BMP für die Brille muss ${WIDTH}×$HEIGHT sein" }
        val out = ByteArray(FILE_SIZE)
        header(out)
        for (y in 0 until HEIGHT) {
            val row = HEADER_SIZE + (HEIGHT - 1 - y) * ROW_BYTES
            for (xb in 0 until ROW_BYTES) {
                var b = 0
                for (bit in 0 until 8) {
                    val ink = bitmap[xb * 8 + bit, y]
                    val lit = if (inkIsLit) ink else !ink
                    // leuchtend = Index 0 → Bit 0; dunkel = Index 1 → Bit 1
                    if (!lit) b = b or (0x80 ushr bit)
                }
                out[row + xb] = b.toByte()
            }
        }
        return out
    }

    private fun header(o: ByteArray) {
        o[0] = 'B'.code.toByte(); o[1] = 'M'.code.toByte()
        le32(o, 2, FILE_SIZE)
        le32(o, 10, HEADER_SIZE)
        le32(o, 14, 40)
        le32(o, 18, WIDTH)
        le32(o, 22, HEIGHT)
        le16(o, 26, 1)
        le16(o, 28, 1)
        le32(o, 30, 0)
        le32(o, 34, PIXEL_BYTES + TRAILER)
        le32(o, 38, 2834)
        le32(o, 42, 2834)
        le32(o, 46, 0)
        le32(o, 50, 0)
        // Palette: Index 0 weiß, Index 1 schwarz
        o[54] = 0xff.toByte(); o[55] = 0xff.toByte(); o[56] = 0xff.toByte(); o[57] = 0
        o[58] = 0; o[59] = 0; o[60] = 0; o[61] = 0
    }

    private fun le32(o: ByteArray, p: Int, v: Int) {
        o[p] = v.toByte(); o[p + 1] = (v shr 8).toByte(); o[p + 2] = (v shr 16).toByte(); o[p + 3] = (v shr 24).toByte()
    }

    private fun le16(o: ByteArray, p: Int, v: Int) {
        o[p] = v.toByte(); o[p + 1] = (v shr 8).toByte()
    }
}
