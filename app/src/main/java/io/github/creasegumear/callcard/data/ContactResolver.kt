package io.github.creasegumear.callcard.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.GroupMembership
import android.provider.ContactsContract.CommonDataKinds.Identity
import android.provider.ContactsContract.CommonDataKinds.Nickname
import android.provider.ContactsContract.CommonDataKinds.Note
import android.provider.ContactsContract.CommonDataKinds.Organization
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.Photo
import android.provider.ContactsContract.CommonDataKinds.Relation
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import android.provider.ContactsContract.CommonDataKinds.Website
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.Groups
import android.provider.ContactsContract.PhoneLookup
import io.github.creasegumear.callcard.model.ContactInfo
import io.github.creasegumear.callcard.model.FieldCatalog
import io.github.creasegumear.callcard.model.FieldValue
import java.time.LocalDate
import java.time.MonthDay
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Reads everything the card can show for one contact. Measured at 7–45 ms on the Pixel 8. */
object ContactResolver {

    private val handledMimetypes = setOf(
        Nickname.CONTENT_ITEM_TYPE, Organization.CONTENT_ITEM_TYPE, Note.CONTENT_ITEM_TYPE,
        GroupMembership.CONTENT_ITEM_TYPE, Email.CONTENT_ITEM_TYPE, StructuredPostal.CONTENT_ITEM_TYPE,
        Website.CONTENT_ITEM_TYPE, Relation.CONTENT_ITEM_TYPE, Event.CONTENT_ITEM_TYPE,
        // Not shown as fields:
        StructuredName.CONTENT_ITEM_TYPE, Phone.CONTENT_ITEM_TYPE, Photo.CONTENT_ITEM_TYPE,
        Identity.CONTENT_ITEM_TYPE,
    )

    fun hasPermission(ctx: Context) =
        ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    /**
     * Returns null when the number isn't in the address book (no card is shown).
     * When several separate contacts share the number, their fields are merged into one card.
     */
    fun lookupNumber(ctx: Context, number: String): ContactInfo? {
        if (!hasPermission(ctx)) return null
        val uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        val matches = mutableListOf<ContactInfo>()
        val seen = mutableSetOf<Long>()
        ctx.contentResolver.query(
            uri,
            arrayOf(
                PhoneLookup._ID, PhoneLookup.DISPLAY_NAME, PhoneLookup.PHOTO_THUMBNAIL_URI,
                PhoneLookup.TYPE, PhoneLookup.LABEL,
            ),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                if (!seen.add(id)) continue // same contact listed twice (e.g. number saved twice)
                val phoneLabel = Phone.getTypeLabel(ctx.resources, c.getInt(3), c.getString(4)).toString()
                matches += load(ctx, id, c.getString(1), c.getString(2), phoneLabel)
            }
        }
        return merge(matches)
    }

    /**
     * Combines several contacts into one card: each field lists every distinct value across the
     * contacts (first contact's values first), so a company present on only one contact still shows.
     */
    private fun merge(contacts: List<ContactInfo>): ContactInfo? {
        if (contacts.size <= 1) return contacts.firstOrNull()
        val values = linkedMapOf<String, MutableList<FieldValue>>()
        for (contact in contacts) {
            for ((fieldId, list) in contact.values) {
                val merged = values.getOrPut(fieldId) { mutableListOf() }
                for (v in list) {
                    // Same text (ignoring case/spacing) counts once, even if its type label differs.
                    if (merged.none { it.text.equals(v.text, ignoreCase = true) }) merged += v
                }
            }
        }
        val first = contacts.first()
        return ContactInfo(
            contactId = first.contactId,
            displayName = first.displayName,
            photoUri = contacts.firstNotNullOfOrNull { it.photoUri },
            values = values,
            contactCount = contacts.size,
        )
    }

    /** For the "Test card" button: a contact URI from the system contact picker. */
    fun byContactUri(ctx: Context, contactUri: Uri): ContactInfo? {
        if (!hasPermission(ctx)) return null
        ctx.contentResolver.query(
            contactUri,
            arrayOf(Contacts._ID, Contacts.DISPLAY_NAME_PRIMARY, Contacts.PHOTO_THUMBNAIL_URI),
            null, null, null,
        )?.use { c ->
            if (!c.moveToFirst()) return null
            return load(ctx, c.getLong(0), c.getString(1), c.getString(2), phoneLabel = null)
        }
        return null
    }

    /** Custom mimetypes present in the address book (e.g. WhatsApp, Signal), as field ids. */
    fun customFieldIds(ctx: Context): Set<String> {
        if (!hasPermission(ctx)) return emptySet()
        val result = mutableSetOf<String>()
        ctx.contentResolver.query(Data.CONTENT_URI, arrayOf(Data.MIMETYPE), null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val mt = c.getString(0) ?: continue
                if (mt !in handledMimetypes) result += FieldCatalog.CUSTOM_PREFIX + mt
            }
        }
        return result
    }

    private fun load(
        ctx: Context,
        contactId: Long,
        displayName: String?,
        photoUri: String?,
        phoneLabel: String?,
    ): ContactInfo {
        val res = ctx.resources
        val values = linkedMapOf<String, MutableList<FieldValue>>()
        fun add(id: String, text: String?, type: CharSequence? = null) {
            val t = text?.trim()
            if (t.isNullOrEmpty()) return
            val list = values.getOrPut(id) { mutableListOf() }
            val v = FieldValue(t, type?.toString()?.takeIf { it.isNotBlank() })
            if (v !in list) list += v
        }

        add(FieldCatalog.NAME, displayName)
        add("phone_label", phoneLabel)

        val groupIds = mutableListOf<Long>()
        ctx.contentResolver.query(
            Data.CONTENT_URI,
            arrayOf(Data.MIMETYPE, Data.DATA1, Data.DATA2, Data.DATA3, Data.DATA4, Data.DATA5),
            "${Data.CONTACT_ID}=?",
            arrayOf(contactId.toString()),
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                val mt = c.getString(0) ?: continue
                val d1 = c.getString(1)
                val d2 = c.getString(2)?.toIntOrNull() ?: 0
                val d3 = c.getString(3)
                when (mt) {
                    Nickname.CONTENT_ITEM_TYPE -> add("nickname", d1)
                    Organization.CONTENT_ITEM_TYPE -> {
                        add("company", d1)
                        add("title", c.getString(4))
                        add("department", c.getString(5))
                    }
                    Note.CONTENT_ITEM_TYPE -> add("note", d1)
                    GroupMembership.CONTENT_ITEM_TYPE -> d1?.toLongOrNull()?.let { groupIds.add(it) }
                    Email.CONTENT_ITEM_TYPE -> add("email", d1, Email.getTypeLabel(res, d2, d3))
                    StructuredPostal.CONTENT_ITEM_TYPE ->
                        add("address", d1?.replace("\n", ", "), StructuredPostal.getTypeLabel(res, d2, d3))
                    Website.CONTENT_ITEM_TYPE -> add("website", d1)
                    Relation.CONTENT_ITEM_TYPE -> add("relation", d1, Relation.getTypeLabel(res, d2, d3))
                    Event.CONTENT_ITEM_TYPE ->
                        if (d2 == Event.TYPE_BIRTHDAY) add("birthday", formatDate(d1))
                        else add("event", formatDate(d1), Event.getTypeLabel(res, d2, d3))
                    in handledMimetypes -> Unit
                    else -> add(FieldCatalog.CUSTOM_PREFIX + mt, d1 ?: d3)
                }
            }
        }
        groupTitles(ctx, groupIds).forEach { add("groups", it) }

        return ContactInfo(contactId, displayName ?: "", photoUri, values)
    }

    /** User-created labels only; system groups like "My Contacts" are skipped. */
    private fun groupTitles(ctx: Context, ids: List<Long>): List<String> {
        if (ids.isEmpty()) return emptyList()
        val titles = mutableListOf<String>()
        ctx.contentResolver.query(
            Groups.CONTENT_URI,
            arrayOf(Groups.TITLE, Groups.SYSTEM_ID),
            "${Groups._ID} IN (${ids.joinToString(",")})",
            null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val title = c.getString(0)
                if (c.isNull(1) && !title.isNullOrBlank() && title !in titles) titles += title
            }
        }
        return titles
    }

    /** "1985-03-14" -> "Mar 14, 1985"; "--03-14" (no year) -> "Mar 14". */
    private fun formatDate(raw: String?): String? {
        if (raw == null) return null
        return try {
            if (raw.startsWith("--")) {
                MonthDay.parse(raw).atYear(2000).format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
            } else {
                LocalDate.parse(raw.take(10)).format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
            }
        } catch (e: Exception) {
            raw
        }
    }
}
