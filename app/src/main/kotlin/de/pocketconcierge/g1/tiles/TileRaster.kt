package de.pocketconcierge.g1.tiles

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/** Interaktion eines Fokusziels (`a`), wird unverändert an POST /interaction geschickt. */
data class TileAction(val action: String, val item: String? = null, val value: String? = null)

/** Zelle der Vormerkung `p`: (x, y) im Raster des Fokusziels bekommt die Tile-ID [id]. */
data class PendingCell(val x: Int, val y: Int, val id: Int)

/** Fokusziel (Vertrag § 2): Zeile [y], Spannweite [x]…[x]+[w]; genau eins von [action] oder [close]. */
data class FocusTarget(
    val y: Int,
    val x: Int,
    val w: Int,
    val action: TileAction? = null,
    val pending: List<PendingCell> = emptyList(),
    val close: Boolean = false,
)

/** Feld für den Gerätestatus: [n] Zellen ab ([x], [y]). */
data class StatusField(val y: Int, val x: Int, val n: Int)

/** Raster aus Tile-IDs (Vertrag tiles-1 § 2). Bit 12 = invertiert, `id & 0x0FFF` = Zell-ID. */
class TileRaster(
    val w: Int,
    val h: Int,
    val t: IntArray,
    val targets: List<FocusTarget> = emptyList(),
    val status: StatusField? = null,
    val fixTop: Int = 0,
    val fixBottom: Int = 0,
) {
    init {
        require(w > 0 && h > 0 && t.size == w * h) { "Raster ${w}×$h mit ${t.size} Zellen" }
    }

    operator fun get(x: Int, y: Int): Int = t[y * w + x]
}

/** Hülle einer Karte im Format tiles-1 (Vertrag § 3). [raw] wird für die Offline-Ansicht gespeichert. */
class TileEnvelope(
    val id: Long,
    val key: String?,
    val job: String?,
    val ansicht: String,
    val raster: TileRaster,
    val raw: JsonObject,
) {
    /** `basis` = Tageskarte, alles andere ist ein Fenster. */
    val isBase: Boolean get() = ansicht == "basis"
}

/** Nachsichtiger Parser: kaputte Hüllen ergeben null, fehlende Zellen werden mit 0 aufgefüllt. */
object TileParser {
    private const val MAX_CELLS = 64 * 1024

    fun envelope(o: JsonObject): TileEnvelope? {
        val id = (o["id"] as? JsonPrimitive)?.longOrNull ?: return null
        val r = (o["r"] as? JsonObject)?.let(::raster) ?: return null
        return TileEnvelope(
            id = id,
            key = (o["key"] as? JsonPrimitive)?.contentOrNull,
            job = (o["job"] as? JsonPrimitive)?.contentOrNull,
            ansicht = (o["ansicht"] as? JsonPrimitive)?.contentOrNull ?: "fenster",
            raster = r,
            raw = o,
        )
    }

    fun envelope(text: String): TileEnvelope? = try {
        (Json.parseToJsonElement(text) as? JsonObject)?.let(::envelope)
    } catch (e: Exception) {
        null
    }

    fun raster(o: JsonObject): TileRaster? {
        val w = (o["w"] as? JsonPrimitive)?.intOrNull ?: return null
        val h = (o["h"] as? JsonPrimitive)?.intOrNull ?: return null
        if (w <= 0 || h <= 0 || w.toLong() * h > MAX_CELLS) return null
        val src = o["t"] as? JsonArray ?: return null
        val t = IntArray(w * h) { i -> ((src.getOrNull(i) as? JsonPrimitive)?.intOrNull ?: 0) and 0x7FFF }
        val targets = (o["f"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.let(::target) }
        val st = ints(o["st"])?.takeIf { it.size >= 3 }?.let { StatusField(it[0], it[1], it[2]) }
        val fix = ints(o["fix"]).orEmpty()
        return TileRaster(
            w, h, t, targets, st,
            fixTop = fix.getOrElse(0) { 0 }.coerceIn(0, h),
            fixBottom = fix.getOrElse(1) { 0 }.coerceIn(0, h),
        )
    }

    private fun target(o: JsonObject): FocusTarget? {
        val y = (o["y"] as? JsonPrimitive)?.intOrNull ?: return null
        val x = (o["x"] as? JsonPrimitive)?.intOrNull ?: 0
        val w = (o["w"] as? JsonPrimitive)?.intOrNull ?: 1
        val a = (o["a"] as? JsonObject)?.let { a ->
            TileAction(
                action = (a["action"] as? JsonPrimitive)?.contentOrNull ?: "choose",
                item = (a["item"] as? JsonPrimitive)?.contentOrNull,
                value = (a["value"] as? JsonPrimitive)?.contentOrNull,
            )
        }
        val close = (o["close"] as? JsonPrimitive)?.booleanOrNull == true
        if (a == null && !close) return null
        val p = (o["p"] as? JsonArray).orEmpty().mapNotNull { c -> ints(c)?.takeIf { it.size >= 3 }?.let { PendingCell(it[0], it[1], it[2]) } }
        return FocusTarget(y, x, w, a, p, close)
    }

    private fun ints(e: Any?): List<Int>? = (e as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.intOrNull }
}
