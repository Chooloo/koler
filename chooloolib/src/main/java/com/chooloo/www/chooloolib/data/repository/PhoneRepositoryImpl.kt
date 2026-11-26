package com.chooloo.www.chooloolib.data.repository

import android.Manifest.permission.READ_CONTACTS
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Organization
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.PhoneLookup as PhoneLookupContract
import android.telephony.PhoneNumberUtils
import android.util.Log
import com.chooloo.www.chooloolib.data.source.ContentQuery
import com.chooloo.www.chooloolib.data.source.ContentSource
import com.chooloo.www.chooloolib.di.IoDispatcher
import com.chooloo.www.chooloolib.domain.model.PhoneLookup
import com.chooloo.www.chooloolib.domain.repository.PhoneRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

@Singleton
class PhoneRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val contentSource: ContentSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : PhoneRepository {
    override fun isSame(first: String, second: String): Boolean = first == second ||
        (
            first.any(Char::isDigit) &&
                second.any(Char::isDigit) &&
                PhoneNumberUtils.compare(context, first, second)
            )

    override suspend fun lookup(number: String): PhoneLookup? = withContext(ioDispatcher) {
        if (number.isBlank() || context.checkSelfPermission(READ_CONTACTS) != PERMISSION_GRANTED) {
            return@withContext null
        }
        runCatching {
            contentSource.queryAll(
                ContentQuery(
                    uri = Uri.withAppendedPath(
                        PhoneLookupContract.CONTENT_FILTER_URI,
                        Uri.encode(number),
                    ),
                    projection = arrayOf(
                        PhoneLookupContract.TYPE,
                        PhoneLookupContract.LABEL,
                        PhoneLookupContract.PHOTO_URI,
                        PhoneLookupContract.CONTACT_ID,
                        PhoneLookupContract.PHOTO_FILE_ID,
                        PhoneLookupContract.DISPLAY_NAME,
                    ),
                ),
            ) { row ->
                val photoUri = row.string(PhoneLookupContract.PHOTO_URI)
                PhoneLookup(
                    contactId = row.long(PhoneLookupContract.CONTACT_ID),
                    name = row.string(PhoneLookupContract.DISPLAY_NAME),
                    label = row.string(PhoneLookupContract.LABEL),
                    type = row.int(PhoneLookupContract.TYPE),
                    photoUri = photoUri,
                    largePhotoUri = photoUri.takeIf {
                        row.string(PhoneLookupContract.PHOTO_FILE_ID) != null
                    },
                )
            }.firstOrNull()?.let { it.copy(company = companyOf(it.contactId)) }
        }.onFailure { Log.e(TAG, "Contact lookup failed", it) }.getOrNull()
    }

    override suspend fun lookupAll(numbers: Set<String>): Map<String, PhoneLookup> =
        withContext(ioDispatcher) {
            if (numbers.isEmpty() ||
                context.checkSelfPermission(READ_CONTACTS) != PERMISSION_GRANTED
            ) {
                return@withContext emptyMap()
            }
            runCatching {
                val phonesByMinMatch = contentSource.queryAll(
                    ContentQuery(
                        uri = Phone.CONTENT_URI,
                        projection = arrayOf(
                            Phone.NUMBER,
                            Phone.TYPE,
                            Phone.LABEL,
                            Phone.PHOTO_URI,
                            Phone.CONTACT_ID,
                            Phone.DISPLAY_NAME,
                        ),
                    ),
                ) { row ->
                    row.string(Phone.NUMBER).orEmpty() to PhoneLookup(
                        contactId = row.long(Phone.CONTACT_ID),
                        name = row.string(Phone.DISPLAY_NAME),
                        label = row.string(Phone.LABEL),
                        type = row.int(Phone.TYPE),
                        photoUri = row.string(Phone.PHOTO_URI),
                    )
                }.groupBy { (phone, _) -> PhoneNumberUtils.toCallerIDMinMatch(phone) }
                numbers.mapNotNull { number ->
                    PhoneNumberUtils.toCallerIDMinMatch(number)
                        .takeIf { it.isNotEmpty() }
                        ?.let { phonesByMinMatch[it] }
                        ?.filter { (phone, _) -> isSame(phone, number) }
                        ?.minByOrNull { (phone, _) ->
                            abs(
                                PhoneNumberUtils.normalizeNumber(phone).length -
                                    PhoneNumberUtils.normalizeNumber(number).length,
                            )
                        }
                        ?.let { (_, lookup) -> number to lookup }
                }.toMap()
            }.onFailure { Log.e(TAG, "Bulk contact lookup failed", it) }.getOrDefault(emptyMap())
        }

    private fun companyOf(contactId: Long): String? = contentSource.queryAll(
        ContentQuery(
            uri = Data.CONTENT_URI,
            projection = arrayOf(Organization.COMPANY),
            selection = "${Data.CONTACT_ID} = ? AND ${Data.MIMETYPE} = ?",
            selectionArgs = arrayOf(contactId.toString(), Organization.CONTENT_ITEM_TYPE),
        ),
    ) { row -> row.string(Organization.COMPANY) }.firstOrNull { !it.isNullOrBlank() }

    private companion object {
        const val TAG = "PhoneRepository"
    }
}
