package de.pocketconcierge.g1.card

import kotlinx.serialization.json.JsonObject

/** Karte nach der Karten-DSL v1 (docs/kontext/03-karten-dsl.md), ergänzt vom Server um id, job und ts. */
data class Card(
    /** seq des Servers, Cursor für `since`. null bei lokalen Karten (z. B. Fehlerkarten der App). */
    val id: Long?,
    val job: String?,
    val title: String,
    val kind: String?,
    val key: String?,
    val topic: String?,
    val elements: List<Element>,
    val choices: List<Choice>,
    /** Original-JSON zum Speichern (Offline-Ansicht). */
    val raw: JsonObject,
) {
    val checklistItems: List<ChecklistItem>
        get() = elements.filterIsInstance<Element.Checklist>().flatMap { it.items.take(MAX_ITEMS) }

    companion object {
        const val MAX_ITEMS = 6
    }
}

data class Choice(val label: String, val value: String)

data class ChecklistItem(val id: String, val s: String, val done: Boolean)

sealed interface Element {
    data class Text(val s: String) : Element
    data class Bullets(val items: List<String>) : Element
    data class Icon(val tile: Int?) : Element
    data class Bar(val value: Double, val label: String) : Element
    data class Kv(val k: String, val v: String) : Element
    data object Sep : Element
    data class Checklist(val items: List<ChecklistItem>) : Element
    /** Unbekannter Typ (z. B. `image`, `anim` ab V2): wird übersprungen. */
    data class Unknown(val t: String) : Element
}
