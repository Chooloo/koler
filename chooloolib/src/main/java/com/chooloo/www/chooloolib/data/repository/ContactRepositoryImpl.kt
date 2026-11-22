package com.chooloo.www.chooloolib.data.repository

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Organization
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import androidx.core.net.toUri
import com.chooloo.www.chooloolib.data.source.ContentException
import com.chooloo.www.chooloolib.data.source.ContentQuery
import com.chooloo.www.chooloolib.data.source.ContentSource
import com.chooloo.www.chooloolib.data.source.CursorRow
import com.chooloo.www.chooloolib.di.IoDispatcher
import com.chooloo.www.chooloolib.domain.enum.ChatApp
import com.chooloo.www.chooloolib.domain.enum.ContactOrder
import com.chooloo.www.chooloolib.domain.model.Chat
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.domain.model.ContactDetails
import com.chooloo.www.chooloolib.domain.model.Phone as PhoneModel
import com.chooloo.www.chooloolib.domain.repository.ContactRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Singleton
class ContactRepositoryImpl @Inject constructor(
    private val contentResolver: ContentResolver,
    private val contentSource: ContentSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ContactRepository {
    override fun contacts(filter: String, order: ContactOrder): Flow<List<Contact>> =
        contentSource.observeAll(
            ContentQuery(
                uri = if (filter.isEmpty()) {
                    Contacts.CONTENT_URI
                } else {
                    Uri.withAppendedPath(Contacts.CONTENT_FILTER_URI, Uri.encode(filter))
                },
                projection = PROJECTION,
                selection = "${order.nameColumn} IS NOT NULL",
                sortOrder = "${order.sortKeyColumn} ASC",
            ),
        ) { row -> toContact(row, order.nameColumn) }
            .map { contacts ->
                val numbers = primaryNumbers()
                contacts.map { it.copy(number = numbers[it.id]) }
            }
            .flowOn(ioDispatcher)

    override fun contact(contactId: Long): Flow<Contact?> = contentSource.observeAll(
        ContentQuery(
            uri = ContentUris.withAppendedId(Contacts.CONTENT_URI, contactId),
            projection = PROJECTION,
        ),
        ::toContact,
    )
        .map { contacts ->
            contacts.firstOrNull()?.let { it.copy(number = primaryNumbers(contactId)[it.id]) }
        }
        .flowOn(ioDispatcher)

    override fun details(contactId: Long): Flow<ContactDetails> = combine(
        contentSource.observeAll(
            ContentQuery(
                uri = Phone.CONTENT_URI,
                projection = arrayOf(Phone.NUMBER, Phone.TYPE, Phone.LABEL),
                selection = "${Phone.CONTACT_ID} = ?",
                selectionArgs = arrayOf(contactId.toString()),
                sortOrder = PRIMARY_FIRST,
            ),
        ) { row ->
            PhoneModel(
                number = row.string(Phone.NUMBER).orEmpty(),
                type = row.int(Phone.TYPE),
                label = row.string(Phone.LABEL),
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
            phones = phones.distinctBy { it.number },
            emails = dataOf(Email.CONTENT_ITEM_TYPE).distinct(),
            organization = dataOf(Organization.CONTENT_ITEM_TYPE).firstOrNull(),
            chats = chatsOf(rows),
        )
    }.flowOn(ioDispatcher)

    override suspend fun contactIdOf(link: String): Long? = withContext(ioDispatcher) {
        val uri = link.toUri()
        val lookupUri = if (contentResolver.getType(uri) == RawContacts.CONTENT_ITEM_TYPE) {
            RawContacts.getContactLookupUri(contentResolver, uri)
        } else {
            uri
        }
        lookupUri?.let { Contacts.lookupContact(contentResolver, it) }?.let(ContentUris::parseId)
    }

    override suspend fun deleteContact(contactId: Long) {
        val deleted = withContext(ioDispatcher) {
            contentResolver.delete(
                ContentUris.withAppendedId(Contacts.CONTENT_URI, contactId),
                null,
                null,
            )
        }
        if (deleted == 0) throw ContentException.RowNotChanged(Contacts.CONTENT_URI, contactId)
    }

    override suspend fun setFavorite(contactId: Long, isFavorite: Boolean) {
        val values = ContentValues().apply { put(Contacts.STARRED, if (isFavorite) 1 else 0) }
        val updated = withContext(ioDispatcher) {
            contentResolver.update(
                ContentUris.withAppendedId(Contacts.CONTENT_URI, contactId),
                values,
                null,
                null,
            )
        }
        if (updated == 0) throw ContentException.RowNotChanged(Contacts.CONTENT_URI, contactId)
    }

    private fun primaryNumbers(contactId: Long? = null): Map<Long, String> = contentSource.queryAll(
        ContentQuery(
            uri = Phone.CONTENT_URI,
            projection = arrayOf(Phone.CONTACT_ID, Phone.NUMBER),
            selection = contactId?.let { "${Phone.CONTACT_ID} = ?" },
            selectionArgs = contactId?.let { arrayOf(it.toString()) },
            sortOrder = PRIMARY_FIRST,
        ),
    ) { it.long(Phone.CONTACT_ID) to it.string(Phone.NUMBER) }
        .filter { it.second != null }
        .distinctBy { it.first }
        .associate { it.first to it.second!! }

    private fun toContact(row: CursorRow, nameColumn: String = Contacts.DISPLAY_NAME_PRIMARY) =
        Contact(
            id = row.long(Contacts._ID),
            name = row.string(nameColumn),
            photoUri = row.string(Contacts.PHOTO_URI) ?: row.string(Contacts.PHOTO_THUMBNAIL_URI),
            isFavorite = row.int(Contacts.STARRED) == 1,
        )

    internal data class DataRow(val id: Long, val mimeType: String?, val value: String?)

    companion object {
        private val CHAT_MIME_TYPES = mapOf(
            ChatApp.WHATSAPP to "vnd.android.cursor.item/vnd.com.whatsapp.profile",
            ChatApp.SIGNAL to "vnd.android.cursor.item/vnd.org.thoughtcrime.securesms.contact",
            ChatApp.TELEGRAM to
                "vnd.android.cursor.item/vnd.org.telegram.messenger.android.profile",
        )
        private val DETAIL_MIME_TYPES = arrayOf(
            Email.CONTENT_ITEM_TYPE,
            Organization.CONTENT_ITEM_TYPE,
        ) + CHAT_MIME_TYPES.values
        private const val PRIMARY_FIRST = "${Phone.IS_SUPER_PRIMARY} DESC, ${Phone.IS_PRIMARY} DESC"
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

        internal fun chatsOf(rows: List<DataRow>): List<Chat> = ChatApp.entries.mapNotNull { app ->
            rows.firstOrNull { it.mimeType == CHAT_MIME_TYPES[app] }?.let { Chat(app, it.id) }
        }
    }
}
