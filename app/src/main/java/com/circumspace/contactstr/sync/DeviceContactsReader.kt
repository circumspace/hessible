package com.circumspace.contactstr.sync

import android.content.Context
import android.database.Cursor
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.Note
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import android.provider.ContactsContract.CommonDataKinds.Website
import android.provider.ContactsContract.RawContacts
import com.circumspace.contactstr.data.DeviceContactImport
import com.circumspace.contactstr.data.DeviceContactImport.AccountKey
import com.circumspace.contactstr.data.DeviceContactImport.Field

/** Reads every non-deleted contact on the phone, across all accounts, for [DeviceContactImport]. */
class DeviceContactsReader(private val context: Context) {

    fun read(): DeviceContactImport.Snapshot {
        val resolver = context.contentResolver
        val rawById = HashMap<Long, DeviceContactImport.RawEntry>()

        resolver.query(
            RawContacts.CONTENT_URI,
            arrayOf(RawContacts._ID, RawContacts.CONTACT_ID, RawContacts.ACCOUNT_TYPE, RawContacts.ACCOUNT_NAME),
            "${RawContacts.DELETED}=0",
            null,
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                if (c.isNull(1)) continue
                rawById[c.getLong(0)] = DeviceContactImport.RawEntry(
                    rawId = c.getLong(0),
                    contactId = c.getLong(1),
                    account = AccountKey(c.stringOrNull(2), c.stringOrNull(3)),
                )
            }
        }

        val rows = ArrayList<DeviceContactImport.Row>()
        val displayNames = HashMap<Long, String>()
        val mimeTypes = FIELD_BY_MIME.keys.toTypedArray()

        resolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(
                ContactsContract.Data.RAW_CONTACT_ID,
                ContactsContract.Data.MIMETYPE,
                ContactsContract.Data.DATA1,
                ContactsContract.Data.DATA2,
                ContactsContract.Data.IS_PRIMARY,
                ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
            ),
            "${ContactsContract.Data.MIMETYPE} IN (${mimeTypes.joinToString { "?" }})",
            mimeTypes,
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                val raw = rawById[c.getLong(0)] ?: continue
                c.stringOrNull(5)?.let { displayNames.putIfAbsent(raw.contactId, it) }
                val mime = c.stringOrNull(1) ?: continue
                val field = FIELD_BY_MIME[mime] ?: continue
                if (field == Field.BIRTHDAY && c.stringOrNull(3) != Event.TYPE_BIRTHDAY.toString()) continue
                val value = c.stringOrNull(2) ?: continue
                rows += DeviceContactImport.Row(
                    contactId = raw.contactId,
                    account = raw.account,
                    field = field,
                    value = value,
                    primary = c.getInt(4) != 0,
                )
            }
        }

        return DeviceContactImport.Snapshot(rawById.values.toList(), rows, displayNames)
    }

    private fun Cursor.stringOrNull(index: Int): String? = if (isNull(index)) null else getString(index)

    private companion object {
        val FIELD_BY_MIME = mapOf(
            StructuredName.CONTENT_ITEM_TYPE to Field.NAME,
            Phone.CONTENT_ITEM_TYPE to Field.PHONE,
            Email.CONTENT_ITEM_TYPE to Field.EMAIL,
            StructuredPostal.CONTENT_ITEM_TYPE to Field.ADDRESS,
            Website.CONTENT_ITEM_TYPE to Field.WEBSITE,
            Note.CONTENT_ITEM_TYPE to Field.NOTE,
            Event.CONTENT_ITEM_TYPE to Field.BIRTHDAY,
        )
    }
}
