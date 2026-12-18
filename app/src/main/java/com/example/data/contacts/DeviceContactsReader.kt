package com.example.data.contacts

import android.content.Context
import android.provider.ContactsContract
import com.example.domain.phone.PhoneNormalizationResult
import com.example.domain.phone.PhoneNumberUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DeviceContactEntry(
    val displayName: String,
    val phoneE164: String,
    val phoneHash: String,
)

class DeviceContactsReader(private val appContext: Context) {

    suspend fun readNormalizedContacts(defaultCountryCode: String = "+880"): List<DeviceContactEntry> =
        withContext(Dispatchers.IO) {
            val results = LinkedHashMap<String, DeviceContactEntry>()
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
            )
            appContext.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                    val rawNumber = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    val normalized = PhoneNumberUtils.normalizeToE164(rawNumber, defaultCountryCode)
                    if (normalized is PhoneNormalizationResult.Valid && !results.containsKey(normalized.e164)) {
                        val e164 = normalized.e164
                        results[e164] = DeviceContactEntry(
                            displayName = name.ifBlank { e164 },
                            phoneE164 = e164,
                            phoneHash = PhoneNumberUtils.sha256Hex(e164),
                        )
                    }
                }
            }
            results.values.toList()
        }
}
