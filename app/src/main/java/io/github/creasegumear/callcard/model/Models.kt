package io.github.creasegumear.callcard.model

enum class CallSource { CARRIER, GOOGLE_VOICE }

data class IncomingCall(
    val number: String,
    val source: CallSource,
    val timestamp: Long = System.currentTimeMillis(),
)

/** One value of a contact field, e.g. text="jane@work.com", type="Work". */
data class FieldValue(val text: String, val type: String? = null)

data class ContactInfo(
    val contactId: Long,
    val displayName: String,
    val photoUri: String?,
    /** Field id (see [FieldCatalog]) to its values, in address-book order. */
    val values: Map<String, List<FieldValue>>,
    /** How many separate contacts share the number and were merged into this card. */
    val contactCount: Int = 1,
)

/** A line as drawn on the card. */
data class CardLine(
    val fieldId: String,
    val label: String?,
    val text: String,
    val size: TextSize,
)

object FieldCatalog {
    data class Def(val id: String, val label: String)

    const val NAME = "name"
    const val CUSTOM_PREFIX = "custom:"

    val standard = listOf(
        Def(NAME, "Name"),
        Def("nickname", "Nickname"),
        Def("company", "Company"),
        Def("title", "Job title"),
        Def("department", "Department"),
        Def("phone_label", "Number type (Mobile, Work…)"),
        Def("groups", "Groups / labels"),
        Def("note", "Notes"),
        Def("email", "Email"),
        Def("address", "Address"),
        Def("website", "Website"),
        Def("relation", "Relationship"),
        Def("birthday", "Birthday"),
        Def("event", "Other dates"),
    )

    val defaultEnabled = setOf(NAME, "nickname", "company", "title", "groups", "note")

    fun label(id: String): String =
        standard.firstOrNull { it.id == id }?.label ?: customLabel(id)

    /** "custom:vnd.android.cursor.item/vnd.com.whatsapp.profile" -> "com.whatsapp.profile (app data)" */
    private fun customLabel(id: String): String =
        id.removePrefix(CUSTOM_PREFIX).substringAfterLast('/').removePrefix("vnd.") + " (app data)"
}

/** Turns a resolved contact into the lines to draw, following the user's field settings. */
fun buildCardLines(info: ContactInfo, settings: CardSettings): List<CardLine> =
    settings.fields
        .asSequence()
        .filter { it.enabled }
        .mapNotNull { cfg ->
            val values = info.values[cfg.id].orEmpty()
            if (values.isEmpty()) return@mapNotNull null
            val text = values.joinToString(" · ") { v ->
                if (v.type.isNullOrBlank()) v.text else "${v.text} (${v.type})"
            }
            CardLine(
                fieldId = cfg.id,
                label = if (cfg.showLabel) FieldCatalog.label(cfg.id).substringBefore(" (") else null,
                text = text,
                size = cfg.size,
            )
        }
        .take(settings.maxLines)
        .toList()
