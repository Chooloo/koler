package com.chooloo.www.chooloolib.data.repository

import android.Manifest.permission.READ_CONTACTS
import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Organization
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.Groups
import android.provider.ContactsContract.RawContacts
import android.provider.ContactsContract.Settings
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import androidx.core.net.toUri
import com.chooloo.www.chooloolib.data.source.ContentQuery
import com.chooloo.www.chooloolib.data.source.ContentSource
import com.chooloo.www.chooloolib.data.source.CursorRow
import com.chooloo.www.chooloolib.di.IoDispatcher
import com.chooloo.www.chooloolib.domain.enum.ChatApp
import com.chooloo.www.chooloolib.domain.enum.ContactOrder
import com.chooloo.www.chooloolib.domain.model.Chat
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.domain.model.ContactAccount
import com.chooloo.www.chooloolib.domain.model.ContactDetails
import com.chooloo.www.chooloolib.domain.model.ContentException
import com.chooloo.www.chooloolib.domain.model.Phone as PhoneModel
import com.chooloo.www.chooloolib.domain.repository.ContactRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Singleton
class ContactRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val contentResolver: ContentResolver,
    private val contentSource: ContentSource,
    private val telephonyManager: TelephonyManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ContactRepository {
    override fun contacts(
        filter: String,
        order: ContactOrder,
        isCustom: Boolean,
    ): Flow<List<Contact>> = contentSource.observeAll(
        ContentQuery(
            uri = Contacts.CONTENT_URI,
            projection = PROJECTION,
            selection = listOfNotNull(
                "${order.nameColumn} IS NOT NULL",
                "${Contacts.IN_VISIBLE_GROUP} = 1".takeIf { isCustom },
            ).joinToString(" AND "),
            sortOrder = "${order.sortKeyColumn} ASC",
        ),
    ) { row -> toContact(row, order.nameColumn) }
        .map { contacts ->
            val matchedIds = providerMatches(filter)
            withNumbers(contacts, phoneRows())
                .filter { it.id in matchedIds || it.matches(filter) }
        }
        .flowOn(ioDispatcher)

    override fun phoneContacts(isCustom: Boolean): Flow<List<Contact>> = flow {
        if (context.checkSelfPermission(READ_CONTACTS) != PERMISSION_GRANTED) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            contentSource.observeAll(
                ContentQuery(
                    uri = Phone.CONTENT_URI,
                    projection = arrayOf(
                        Phone.CONTACT_ID,
                        Phone.DISPLAY_NAME_PRIMARY,
                        Phone.NUMBER,
                        Phone.NORMALIZED_NUMBER,
                        Phone.PHOTO_THUMBNAIL_URI,
                        Phone.STARRED,
                    ),
                    selection = listOfNotNull(
                        "${Phone.NUMBER} IS NOT NULL",
                        "${Phone.IN_VISIBLE_GROUP} = 1".takeIf { isCustom },
                    ).joinToString(" AND "),
                    sortOrder = "${Phone.STARRED} DESC, ${Phone.SORT_KEY_PRIMARY} ASC",
                ),
            ) { row ->
                PhoneContactRow(
                    contact = Contact(
                        id = row.long(Phone.CONTACT_ID),
                        name = row.string(Phone.DISPLAY_NAME_PRIMARY),
                        photoUri = row.string(Phone.PHOTO_THUMBNAIL_URI),
                        number = row.string(Phone.NUMBER),
                        isFavorite = row.int(Phone.STARRED) == 1,
                    ),
                    normalizedNumber = row.string(Phone.NORMALIZED_NUMBER),
                )
            }.map { rows ->
                val countryIso = telephonyManager.simCountryIso.uppercase(Locale.ROOT)
                distinctPhoneContacts(rows) {
                    PhoneNumberUtils.formatNumberToE164(it, countryIso)
                }
            },
        )
    }.flowOn(ioDispatcher)

    override fun contact(contactId: Long): Flow<Contact?> = contentSource.observeAll(
        ContentQuery(
            uri = ContentUris.withAppendedId(Contacts.CONTENT_URI, contactId),
            projection = PROJECTION,
        ),
        ::toContact,
    )
        .map { contacts -> withNumbers(contacts, phoneRows(contactId)).firstOrNull() }
        .flowOn(ioDispatcher)

    override fun details(contactId: Long): Flow<ContactDetails> = combine(
        contentSource.observeAll(
            ContentQuery(
                uri = Phone.CONTENT_URI,
                projection = arrayOf(
                    Phone.NUMBER,
                    Phone.TYPE,
                    Phone.LABEL,
                    Phone.NORMALIZED_NUMBER,
                ),
                selection = "${Phone.CONTACT_ID} = ?",
                selectionArgs = arrayOf(contactId.toString()),
                sortOrder = PRIMARY_FIRST,
            ),
        ) { row ->
            PhoneRow(
                phone = PhoneModel(
                    number = row.string(Phone.NUMBER).orEmpty(),
                    type = row.int(Phone.TYPE),
                    label = row.string(Phone.LABEL),
                ),
                normalizedNumber = row.string(Phone.NORMALIZED_NUMBER),
            )
        },
        contentSource.observeAll(
            ContentQuery(
                uri = Data.CONTENT_URI,
                projection = arrayOf(Data._ID, Data.MIMETYPE, Data.DATA1),
                selection = "${Data.CONTACT_ID} = ? AND ${Data.MIMETYPE} IN " +
                    DETAIL_MIME_TYPES.joinToString(prefix = "(", postfix = ")") { "?" },
                selectionArgs = arrayOf(contactId.toString()) + DETAIL_MIME_TYPES,
            ),
        ) { row ->
            DataRow(
                id = row.long(Data._ID),
                mimeType = row.string(Data.MIMETYPE),
                value = row.string(Data.DATA1)?.takeIf(String::isNotBlank),
            )
        },
    ) { phones, rows ->
        fun dataOf(mimeType: String) =
            rows.filter { it.mimeType == mimeType }.mapNotNull { it.value }
        ContactDetails(
            phones = distinctPhones(phones),
            emails = dataOf(Email.CONTENT_ITEM_TYPE).distinct(),
            organization = dataOf(Organization.CONTENT_ITEM_TYPE).firstOrNull(),
            chats = chatsOf(rows),
        )
    }.flowOn(ioDispatcher)

    override fun accounts(): Flow<List<ContactAccount>> = contentSource.observeAll(
        ContentQuery(
            uri = Settings.CONTENT_URI,
            projection = arrayOf(
                Settings.ACCOUNT_TYPE,
                Settings.ACCOUNT_NAME,
                Settings.UNGROUPED_VISIBLE,
            ),
        ),
    ) { row ->
        ContactAccount(
            type = row.string(Settings.ACCOUNT_TYPE),
            name = row.string(Settings.ACCOUNT_NAME),
            isVisible = row.int(Settings.UNGROUPED_VISIBLE) == 1,
        )
    }
        .map { accounts ->
            val withVisibleGroups = accountsWithVisibleGroups()
            accounts
                .map { account ->
                    val hasVisibleGroup = (account.type to account.name) in withVisibleGroups
                    account.copy(isVisible = account.isVisible || hasVisibleGroup)
                }
                .sortedWith(compareBy({ it.type }, { it.name }))
        }
        .flowOn(ioDispatcher)

    override suspend fun contactIdOf(link: String): Long? = withContext(ioDispatcher) {
        val uri = link.toUri()
        try {
            val lookupUri = if (contentResolver.getType(uri) == RawContacts.CONTENT_ITEM_TYPE) {
                RawContacts.getContactLookupUri(contentResolver, uri)
            } else {
                uri
            }
            lookupUri?.let { Contacts.lookupContact(contentResolver, it) }
                ?.let(ContentUris::parseId)
        } catch (error: Exception) {
            throw ContentSource.failure(Contacts.CONTENT_URI.toString(), error)
        }
    }

    override suspend fun deleteContacts(contactIds: List<Long>) = withContext(ioDispatcher) {
        contactIds.chunked(MAX_BATCH_SIZE).forEach { ids ->
            val operations = ids.mapTo(ArrayList()) {
                ContentProviderOperation
                    .newDelete(ContentUris.withAppendedId(Contacts.CONTENT_URI, it))
                    .build()
            }
            try {
                contentResolver.applyBatch(ContactsContract.AUTHORITY, operations)
            } catch (error: Exception) {
                throw ContentSource.failure(Contacts.CONTENT_URI.toString(), error)
            }
        }
    }

    override suspend fun setFavorite(contactId: Long, isFavorite: Boolean) {
        val values = ContentValues().apply { put(Contacts.STARRED, if (isFavorite) 1 else 0) }
        val updated = withContext(ioDispatcher) {
            update(
                uri = ContentUris.withAppendedId(Contacts.CONTENT_URI, contactId),
                values = values,
                selection = null,
                selectionArgs = null,
            )
        }
        if (updated == 0) {
            throw ContentException.RowNotChanged(Contacts.CONTENT_URI.toString(), contactId)
        }
    }

    override suspend fun setIsAccountVisible(account: ContactAccount, isVisible: Boolean) {
        val flag = if (isVisible) 1 else 0
        val columns = listOf(
            Settings.ACCOUNT_TYPE to account.type,
            Settings.ACCOUNT_NAME to account.name,
        )
        val selection = columns.joinToString(" AND ") { (column, value) ->
            if (value == null) "$column IS NULL" else "$column = ?"
        }
        val selectionArgs = columns.mapNotNull { it.second }.toTypedArray()
        withContext(ioDispatcher) {
            val updated = update(
                Settings.CONTENT_URI,
                ContentValues().apply { put(Settings.UNGROUPED_VISIBLE, flag) },
                selection,
                selectionArgs,
            )
            if (updated == 0) throw ContentException.NoMatchingRow(Settings.CONTENT_URI.toString())
            update(
                Groups.CONTENT_URI,
                ContentValues().apply { put(Groups.GROUP_VISIBLE, flag) },
                selection,
                selectionArgs,
            )
        }
    }

    private fun update(
        uri: Uri,
        values: ContentValues,
        selection: String?,
        selectionArgs: Array<String>?,
    ): Int {
        try {
            return contentResolver.update(uri, values, selection, selectionArgs)
        } catch (error: Exception) {
            throw ContentSource.failure(uri.toString(), error)
        }
    }

    private fun providerMatches(filter: String): Set<Long> {
        if (filter.isBlank()) return emptySet()
        return contentSource.queryAll(
            ContentQuery(
                uri = Uri.withAppendedPath(Contacts.CONTENT_FILTER_URI, Uri.encode(filter)),
                projection = arrayOf(Contacts._ID),
            ),
        ) { it.long(Contacts._ID) }.toSet()
    }

    private fun phoneRows(contactId: Long? = null): List<PhoneContactRow> = contentSource.queryAll(
        ContentQuery(
            uri = Phone.CONTENT_URI,
            projection = arrayOf(Phone.CONTACT_ID, Phone.NUMBER, Phone.NORMALIZED_NUMBER),
            selection = contactId?.let { "${Phone.CONTACT_ID} = ?" },
            selectionArgs = contactId?.let { arrayOf(it.toString()) },
            sortOrder = PRIMARY_FIRST,
        ),
    ) { row ->
        PhoneContactRow(
            contact = Contact(
                id = row.long(Phone.CONTACT_ID),
                name = null,
                number = row.string(Phone.NUMBER),
            ),
            normalizedNumber = row.string(Phone.NORMALIZED_NUMBER),
        )
    }

    private fun accountsWithVisibleGroups(): Set<Pair<String?, String?>> = contentSource.queryAll(
        ContentQuery(
            uri = Groups.CONTENT_URI,
            projection = arrayOf(Groups.ACCOUNT_TYPE, Groups.ACCOUNT_NAME),
            selection = "${Groups.GROUP_VISIBLE} = 1 AND ${Groups.DELETED} = 0",
        ),
    ) { it.string(Groups.ACCOUNT_TYPE) to it.string(Groups.ACCOUNT_NAME) }.toSet()

    private fun toContact(row: CursorRow, nameColumn: String = Contacts.DISPLAY_NAME_PRIMARY) =
        Contact(
            id = row.long(Contacts._ID),
            name = row.string(nameColumn),
            photoUri = row.string(Contacts.PHOTO_URI) ?: row.string(Contacts.PHOTO_THUMBNAIL_URI),
            isFavorite = row.int(Contacts.STARRED) == 1,
        )

    internal data class DataRow(val id: Long, val mimeType: String?, val value: String?)

    internal data class PhoneRow(val phone: PhoneModel, val normalizedNumber: String?)

    internal data class PhoneContactRow(val contact: Contact, val normalizedNumber: String?)

    companion object {
        private val CHAT_MIME_TYPES = mapOf(
            ChatApp.WHATSAPP to "vnd.android.cursor.item/vnd.com.whatsapp.profile",
            ChatApp.SIGNAL to "vnd.android.cursor.item/vnd.org.thoughtcrime.securesms.contact",
            ChatApp.TELEGRAM to
                "vnd.android.cursor.item/vnd.org.telegram.messenger.android.profile",
        )
        private val COUNTRY_CODE_LENGTHS = 1..3
        private const val TRUNK_PREFIX = "0"
        private val DETAIL_MIME_TYPES = arrayOf(
            Email.CONTENT_ITEM_TYPE,
            Organization.CONTENT_ITEM_TYPE,
        ) + CHAT_MIME_TYPES.values
        private const val MAX_BATCH_SIZE = 499 // The provider rejects a 500th operation
        private const val PRIMARY_FIRST =
            "${Phone.IS_SUPER_PRIMARY} DESC, ${Phone.IS_PRIMARY} DESC, ${Phone._ID} ASC"
        private val PROJECTION = arrayOf(
            Contacts._ID,
            Contacts.STARRED,
            Contacts.PHOTO_URI,
            Contacts.PHOTO_THUMBNAIL_URI,
            Contacts.DISPLAY_NAME_PRIMARY,
            Contacts.DISPLAY_NAME_ALTERNATIVE,
        )

        private val ContactOrder.nameColumn: String
            get() = when (this) {
                ContactOrder.FIRST_NAME -> Contacts.DISPLAY_NAME_PRIMARY
                ContactOrder.LAST_NAME -> Contacts.DISPLAY_NAME_ALTERNATIVE
            }

        private val ContactOrder.sortKeyColumn: String
            get() = when (this) {
                ContactOrder.FIRST_NAME -> Contacts.SORT_KEY_PRIMARY
                ContactOrder.LAST_NAME -> Contacts.SORT_KEY_ALTERNATIVE
            }

        internal fun distinctPhoneContacts(
            rows: List<PhoneContactRow>,
            toE164: (String) -> String?,
        ): List<Contact> = rows
            .distinctBy { row ->
                val number = row.normalizedNumber?.takeIf(String::isNotBlank)
                    ?: row.contact.number?.filter(Char::isDigit)
                row.contact.id to number
            }
            .groupBy { it.contact.id to it.contact.number }
            .values
            .map { sameNumberRows ->
                val normalizedNumber = sameNumberRows.firstNotNullOfOrNull { row ->
                    row.normalizedNumber?.takeIf(String::isNotBlank)
                }
                sameNumberRows.first().contact.copy(
                    otherNumbers = listOfNotNull(
                        normalizedNumber,
                        normalizedNumber?.let { localNumber(it, toE164) },
                    ),
                )
            }

        internal fun withNumbers(
            contacts: List<Contact>,
            rows: List<PhoneContactRow>,
        ): List<Contact> {
            val rowsById = rows.groupBy { it.contact.id }
            return contacts.map { contact ->
                val contactRows = rowsById[contact.id].orEmpty()
                val numbers = contactRows.mapNotNull { it.contact.number }
                val normalizedNumbers = contactRows.mapNotNull { it.normalizedNumber }
                contact.copy(
                    number = numbers.firstOrNull(),
                    otherNumbers = (numbers.drop(1) + normalizedNumbers)
                        .filter(String::isNotBlank)
                        .distinct(),
                )
            }
        }

        internal fun chatsOf(rows: List<DataRow>): List<Chat> = ChatApp.entries.mapNotNull { app ->
            rows.firstOrNull { it.mimeType == CHAT_MIME_TYPES[app] }?.let { Chat(app, it.id) }
        }

        internal fun distinctPhones(rows: List<PhoneRow>): List<PhoneModel> =
            rows.distinctBy { it.normalizedNumber?.takeIf(String::isNotBlank) ?: it.phone.number }
                .map { it.phone }

        private fun localNumber(e164: String, toE164: (String) -> String?): String? =
            COUNTRY_CODE_LENGTHS
                .map { TRUNK_PREFIX + e164.removePrefix("+").drop(it) }
                .firstOrNull { toE164(it) == e164 }
    }
}
