package com.callcard.spike

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.PhoneLookup

/**
 * Times the address-book lookups the real app will do, so we know how much of
 * the 1-second budget they use.
 */
object ContactProbe {

    /** Returns the display name if found, else null. */
    fun byNumber(ctx: Context, source: String, number: String): String? {
        if (!hasPermission(ctx)) {
            SpikeLog.log(ctx, source, "lookup skipped: READ_CONTACTS not granted")
            return null
        }
        val t0 = System.nanoTime()
        val uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        var contactId: Long? = null
        var name: String? = null
        ctx.contentResolver.query(
            uri,
            arrayOf(PhoneLookup._ID, PhoneLookup.DISPLAY_NAME),
            null, null, null,
        )?.use { c ->
            if (c.moveToFirst()) {
                contactId = c.getLong(0)
                name = c.getString(1)
            }
        }
        val lookupMs = ms(t0)

        val id = contactId
        if (id == null) {
            SpikeLog.log(ctx, source, "lookup '$number': NOT in contacts (${lookupMs} ms)")
            return null
        }

        val t1 = System.nanoTime()
        val mimeCounts = sortedMapOf<String, Int>()
        ctx.contentResolver.query(
            Data.CONTENT_URI,
            arrayOf(Data.MIMETYPE),
            "${Data.CONTACT_ID}=?",
            arrayOf(id.toString()),
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                val mt = c.getString(0).removePrefix("vnd.android.cursor.item/")
                mimeCounts[mt] = (mimeCounts[mt] ?: 0) + 1
            }
        }
        val dataMs = ms(t1)

        SpikeLog.log(
            ctx, source,
            "lookup '$number' -> '$name' (id=$id) phoneLookup=${lookupMs} ms, " +
                "data rows=${mimeCounts.values.sum()} in ${dataMs} ms, mimetypes=$mimeCounts",
        )
        return name
    }

    /** Name-only fallback for Google Voice notifications that carry no number. */
    fun byName(ctx: Context, source: String, displayName: String) {
        if (!hasPermission(ctx)) return
        val t0 = System.nanoTime()
        val count = ctx.contentResolver.query(
            Contacts.CONTENT_URI,
            arrayOf(Contacts._ID),
            "${Contacts.DISPLAY_NAME_PRIMARY}=?",
            arrayOf(displayName),
            null,
        )?.use { it.count } ?: 0
        SpikeLog.log(ctx, source, "name match '$displayName': $count contact(s) in ${ms(t0)} ms")
    }

    private fun hasPermission(ctx: Context) =
        ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    private fun ms(t0: Long) = (System.nanoTime() - t0) / 1_000_000
}
