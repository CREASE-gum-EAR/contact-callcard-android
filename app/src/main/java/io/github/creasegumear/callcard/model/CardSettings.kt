package io.github.creasegumear.callcard.model

import android.view.Gravity
import org.json.JSONArray
import org.json.JSONObject

enum class TextSize(val sp: Float, val short: String) {
    SMALL(14f, "S"), MEDIUM(17f, "M"), LARGE(22f, "L")
}

/** Vertical preset: the card's top edge as a fraction of screen height. */
enum class CardPosition(val fraction: Float, val title: String) {
    TOP(0.15f, "Top"), MIDDLE(0.33f, "Middle"), BOTTOM(0.50f, "Bottom")
}

/** Horizontal preset: which side the card is anchored to. */
enum class HorizontalPosition(val gravity: Int, val title: String) {
    LEFT(Gravity.LEFT, "Left"), CENTER(Gravity.CENTER_HORIZONTAL, "Center"), RIGHT(Gravity.RIGHT, "Right")
}

/**
 * Where the user last dragged the card, as window offsets in px (relative to the
 * horizontal anchor, and to the top of the screen). Cleared when a preset is picked.
 */
data class SavedOffset(val x: Int, val y: Int)

enum class ThemeMode(val title: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

data class FieldConfig(
    val id: String,
    val enabled: Boolean,
    val showLabel: Boolean,
    val size: TextSize,
)

data class CardSettings(
    val fields: List<FieldConfig> = defaultFields(),
    val maxLines: Int = 6,
    val showPhoto: Boolean = true,
    val gvBadge: Boolean = true,
    val position: CardPosition = CardPosition.MIDDLE,
    val hPosition: HorizontalPosition = HorizontalPosition.CENTER,
    val savedOffset: SavedOffset? = null,
    val theme: ThemeMode = ThemeMode.SYSTEM,
) {
    fun updateField(id: String, f: (FieldConfig) -> FieldConfig) =
        copy(fields = fields.map { if (it.id == id) f(it) else it })

    fun moveField(id: String, delta: Int): CardSettings {
        val i = fields.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j !in fields.indices) return this
        val list = fields.toMutableList()
        list.add(j, list.removeAt(i))
        return copy(fields = list)
    }

    /** Adds newly discovered custom (app-specific) fields, switched off, at the end. */
    fun withCustomFields(ids: Collection<String>): CardSettings {
        val known = fields.map { it.id }.toSet()
        val added = ids.filter { it !in known }.sorted().map { FieldConfig(it, false, true, TextSize.MEDIUM) }
        return if (added.isEmpty()) this else copy(fields = fields + added)
    }

    fun toJson(): String = JSONObject().apply {
        put("fields", JSONArray().apply {
            fields.forEach {
                put(
                    JSONObject()
                        .put("id", it.id)
                        .put("on", it.enabled)
                        .put("label", it.showLabel)
                        .put("size", it.size.name),
                )
            }
        })
        put("maxLines", maxLines)
        put("showPhoto", showPhoto)
        put("gvBadge", gvBadge)
        put("position", position.name)
        put("hPosition", hPosition.name)
        savedOffset?.let { put("savedX", it.x); put("savedY", it.y) }
        put("theme", theme.name)
    }.toString()

    companion object {
        const val MAX_LINES_LIMIT = 12

        fun defaultFields() = FieldCatalog.standard.map {
            FieldConfig(
                id = it.id,
                enabled = it.id in FieldCatalog.defaultEnabled,
                showLabel = false,
                size = if (it.id == FieldCatalog.NAME) TextSize.LARGE else TextSize.MEDIUM,
            )
        }

        fun fromJson(json: String?): CardSettings {
            if (json.isNullOrBlank()) return CardSettings()
            return try {
                val o = JSONObject(json)
                val parsed = mutableListOf<FieldConfig>()
                o.optJSONArray("fields")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val f = arr.getJSONObject(i)
                        parsed += FieldConfig(
                            id = f.getString("id"),
                            enabled = f.optBoolean("on"),
                            showLabel = f.optBoolean("label"),
                            size = enumOr(f.optString("size"), TextSize.MEDIUM),
                        )
                    }
                }
                // Fields added in later app versions show up at the end.
                val ids = parsed.map { it.id }.toSet()
                val missing = defaultFields().filter { it.id !in ids }
                CardSettings(
                    fields = parsed + missing,
                    maxLines = o.optInt("maxLines", 6).coerceIn(1, MAX_LINES_LIMIT),
                    showPhoto = o.optBoolean("showPhoto", true),
                    gvBadge = o.optBoolean("gvBadge", true),
                    position = enumOr(o.optString("position"), CardPosition.MIDDLE),
                    hPosition = enumOr(o.optString("hPosition"), HorizontalPosition.CENTER),
                    savedOffset = if (o.has("savedX") && o.has("savedY")) {
                        SavedOffset(o.getInt("savedX"), o.getInt("savedY"))
                    } else null,
                    theme = enumOr(o.optString("theme"), ThemeMode.SYSTEM),
                )
            } catch (e: Exception) {
                CardSettings()
            }
        }

        private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
            enumValues<T>().firstOrNull { it.name == name } ?: default
    }
}
