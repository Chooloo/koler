package com.chooloo.www.chooloolib.testing

import com.chooloo.www.chooloolib.domain.enum.ContactOrder
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.domain.model.ContactAccount
import com.chooloo.www.chooloolib.domain.model.ContactDetails
import com.chooloo.www.chooloolib.domain.repository.ContactRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class FakeContactRepository(
    private val contacts: List<Contact> = emptyList(),
    private val details: Map<Long, ContactDetails> = emptyMap(),
    private val phoneContacts: List<Contact> = emptyList(),
) : ContactRepository {
    val phoneContactsQueries = mutableListOf<Boolean>()

    override fun contacts(
        filter: String,
        order: ContactOrder,
        isCustom: Boolean,
    ): Flow<List<Contact>> = flowOf(contacts)

    override fun phoneContacts(isCustom: Boolean): Flow<List<Contact>> {
        phoneContactsQueries += isCustom
        return flowOf(phoneContacts)
    }

    override fun contact(contactId: Long): Flow<Contact?> =
        flowOf(contacts.firstOrNull { it.id == contactId })

    override fun details(contactId: Long): Flow<ContactDetails> =
        flowOf(details[contactId] ?: ContactDetails())

    override fun accounts(): Flow<List<ContactAccount>> = flowOf(emptyList())

    override suspend fun contactIdOf(link: String): Long? = null

    override suspend fun deleteContact(contactId: Long) = Unit

    override suspend fun setFavorite(contactId: Long, isFavorite: Boolean) = Unit

    override suspend fun setIsAccountVisible(account: ContactAccount, isVisible: Boolean) = Unit
}
