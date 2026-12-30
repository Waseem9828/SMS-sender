package com.example.data.contacts

import android.content.Context
import android.provider.ContactsContract
import com.example.data.sms.SmsUtils
import com.example.model.ContactRecipient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ContactsDataSource(private val context: Context) {

    suspend fun loadDeviceContacts(): List<ContactRecipient> = withContext(Dispatchers.IO) {
        val results = mutableListOf<ContactRecipient>()
        val seenKeys = mutableSetOf<String>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone._ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
            ContactsContract.CommonDataKinds.Phone.LABEL,
        )
        val sortOrder = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC"

        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                sortOrder,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val typeIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.TYPE)
                val labelIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LABEL)

                while (cursor.moveToNext()) {
                    val rowId = cursor.getString(idIdx) ?: continue
                    val rawNumber = cursor.getString(numIdx)?.trim().orEmpty()
                    val normalized = SmsUtils.normalizePhoneNumber(rawNumber)
                    if (normalized.count { it.isDigit() } < 5) continue

                    val rawName = cursor.getString(nameIdx)?.trim().orEmpty()
                    val displayName = rawName.ifBlank { rawNumber }
                    val dedupeKey = "$displayName|$normalized"
                    if (!seenKeys.add(dedupeKey)) continue

                    val type = cursor.getInt(typeIdx)
                    val customLabel = cursor.getString(labelIdx)
                    val typeLabel = ContactsContract.CommonDataKinds.Phone
                        .getTypeLabel(context.resources, type, customLabel)
                        .toString()
                        .ifBlank { "Phone" }

                    results.add(
                        ContactRecipient(
                            id = "device_$rowId",
                            name = displayName,
                            phoneNumber = rawNumber,
                            normalizedNumber = normalized,
                            typeLabel = typeLabel,
                            isManual = false,
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        }
        results
    }
}
