package com.chooloo.www.chooloolib.domain.repository

import com.chooloo.www.chooloolib.domain.enum.ContactOrder
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.domain.model.ContactAccount
import com.chooloo.www.chooloolib.domain.model.ContactDetails
import kotlinx.coroutines.flow.Flow

interface ContactRepository {
    fun contacts(filter: String, order: ContactOrder, isCustom: Boolean): Flow<List<Contact>>
    fun phoneContacts(isCustom: Boolean): Flow<List<Contact>>
    fun contact(contactId: Long): Flow<Contact?>
    fun details(contactId: Long): Flow<ContactDetails>
    fun accounts(): Flow<List<ContactAccount>>
    suspend fun contactIdOf(link: String): Long?
    suspend fun deleteContacts(contactIds: List<Long>)
    suspend fun setFavorite(contactId: Long, isFavorite: Boolean)
    suspend fun setIsAccountVisible(account: ContactAccount, isVisible: Boolean)
}
