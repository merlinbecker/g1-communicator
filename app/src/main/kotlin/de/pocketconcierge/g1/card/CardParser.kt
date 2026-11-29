package de.pocketconcierge.g1.card

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Liest Karten nachsichtig. Unbekannte Elemente werden zu [Element.Unknown], falsche Feldtypen zu
 * leeren Werten. Kaputtes JSON wird zur Textkarte mit Hinweis, nie zum Absturz (NFR „Robust“).
 */
object CardParser {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(text: String, fallbackId: Long? = null): Card {
        val element = try {
            json.parseToJsonElement(text)
        } catch (e: Exception) {
            return errorCard("Karte unlesbar", "Kein gültiges JSON empfangen.", fallbackId)
        }
        if (element !is JsonObject) return errorCard("Karte unlesbar", "Unerwartetes Format.", fallbackId)
        return fromJson(element, fallbackId)
    }

    fun fromJson(o: JsonObject, fallbackId: Long? = null): Card {
        return try {
            Card(
                id = (o["id"] as? JsonPrimitive)?.longOrNull ?: fallbackId,
                job = str(o["job"]).ifEmpty { null },
                title = str(o["title"]),
                kind = str(o["kind"]).ifEmpty { null },
                key = str(o["key"]).ifEmpty { null },
                topic = str(o["topic"]).ifEmpty { null },
                elements = (o["elements"] as? JsonArray).orEmpty().map(::element),
                choices = (o["choices"] as? JsonArray).orEmpty().mapNotNull(::choice),
                raw = o,
            )
        } catch (e: Exception) {
            errorCard("Karte unlesbar", "Die Karte enthält unerwartete Werte.", fallbackId)
        }
    }

    private fun element(e: JsonElement): Element {
        val o = e as? JsonObject ?: return Element.Unknown("?")
        return when (val t = str(o["t"])) {
            "text" -> Element.Text(str(o["s"]))
            "list" -> Element.Bullets((o["items"] as? JsonArray).orEmpty().map { jsString(it) })
            "icon" -> Element.Icon(intOrNull(o["tile"]))
            "bar" -> Element.Bar(
                ((o["value"] as? JsonPrimitive)?.doubleOrNull ?: (o["value"] as? JsonPrimitive)?.content?.toDoubleOrNull() ?: 0.0)
                    .let { if (it.isNaN()) 0.0 else it },
                jsString(o["label"]),
            )
            "kv" -> Element.Kv(jsString(o["k"]), jsString(o["val"]))
            "sep" -> Element.Sep
            "checklist" -> Element.Checklist((o["items"] as? JsonArray).orEmpty().mapNotNull { item ->
                val io = item as? JsonObject ?: return@mapNotNull null
                ChecklistItem(
                    id = str(io["id"]),
                    s = str(io["s"]),
                    done = truthy(io["done"]),
                )
            })
            else -> Element.Unknown(t)
        }
    }

    private fun choice(e: JsonElement): Choice? {
        val o = e as? JsonObject ?: return null
        val value = str(o["value"])
        val label = jsString(o["label"]).ifEmpty { value }
        return Choice(label = label, value = value.ifEmpty { label })
    }

    /** Wie String(x || "") in JavaScript: null, false, 0 und "" werden leer. */
    private fun jsString(e: JsonElement?): String {
        val p = e as? JsonPrimitive ?: return if (e == null || e is JsonNull) "" else e.toString()
        if (p is JsonNull) return ""
        if (p.isString) return p.content
        if (p.booleanOrNull == false) return ""
        if (p.doubleOrNull == 0.0) return ""
        return p.content
    }

    private fun str(e: JsonElement?): String {
        val p = e as? JsonPrimitive ?: return ""
        if (p is JsonNull) return ""
        return p.content
    }

    private fun intOrNull(e: JsonElement?): Int? {
        val d = (e as? JsonPrimitive)?.doubleOrNull ?: return null
        return if (d == Math.floor(d) && d >= Int.MIN_VALUE && d <= Int.MAX_VALUE) d.toInt() else null
    }

    private fun truthy(e: JsonElement?): Boolean {
        val p = e as? JsonPrimitive ?: return e != null && e !is JsonNull
        if (p is JsonNull) return false
        p.booleanOrNull?.let { return it }
        p.doubleOrNull?.let { return it != 0.0 }
        return p.content.isNotEmpty()
    }

    /** Textkarte der App für Fehler (z. B. kaputtes JSON), Form wie eine Serverkarte. */
    fun errorCard(title: String, text: String, id: Long? = null): Card {
        val raw = buildJsonObject {
            if (id != null) put("id", id)
            put("v", 1)
            put("title", title)
            put("kind", "error")
            put("elements", buildJsonArray {
                add(buildJsonObject { put("t", "text"); put("s", text) })
            })
        }
        return fromJson(raw, id)
    }

    fun toJsonString(card: Card): String = card.raw.toString()
}
