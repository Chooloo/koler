package com.chooloo.www.chooloolib.ui.contacts

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chooloo.www.chooloolib.domain.enum.SwipeAction
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.domain.model.ContentException
import com.chooloo.www.chooloolib.domain.model.TelephonyUnavailableException
import com.chooloo.www.chooloolib.domain.repository.ContactRepository
import com.chooloo.www.chooloolib.domain.repository.PreferenceRepository
import com.chooloo.www.chooloolib.domain.usecase.CallNumber
import com.chooloo.www.chooloolib.ui.common.ListUiState
import com.chooloo.www.chooloolib.ui.common.LoadingState
import com.chooloo.www.chooloolib.ui.common.UserMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ContactsViewModel @Inject constructor(
    private val contactRepository: ContactRepository,
    preferenceRepository: PreferenceRepository,
    private val callNumber: CallNumber,
) : ViewModel() {
    data class UiState(
        val items: List<Contact> = emptyList(),
        val loadingState: LoadingState = LoadingState.LOADING,
        val swipeEndAction: SwipeAction = SwipeAction.NOT_SET,
        val swipeStartAction: SwipeAction = SwipeAction.NOT_SET,
        val message: UserMessage? = null,
    )

    private val filter = MutableStateFlow("")
    private val order = preferenceRepository.settings.map { it.contactOrder }.distinctUntilChanged()
    private val isCustom =
        preferenceRepository.settings.map { it.isContactFilterCustom }.distinctUntilChanged()
    private val _selectedIds = MutableStateFlow(emptySet<Long>())
    private val message = MutableStateFlow<UserMessage?>(null)

    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()

    val uiState: StateFlow<UiState> = combine(
        combine(filter, order, isCustom, contactRepository::contacts)
            .flatMapLatest { ListUiState.from(it, TAG) }
            .onEach { list -> retainSelected(list.items) },
        preferenceRepository.settings,
        message,
    ) { list, settings, message ->
        UiState(
            items = list.items,
            loadingState = list.loadingState,
            swipeEndAction = settings.swipeEndAction,
            swipeStartAction = settings.swipeStartAction,
            message = message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    fun onFilterChanged(filter: String) {
        if (filter != this.filter.value) {
            onSelectionCleared()
        }
        this.filter.value = filter
    }

    fun onSelectionToggled(contactId: Long) = _selectedIds.update {
        if (contactId in it) it - contactId else it + contactId
    }

    fun onSelectionCleared() {
        _selectedIds.value = emptySet()
    }

    fun onDeleteConfirmed() {
        val contactIds = _selectedIds.value
        viewModelScope.launch {
            try {
                contactRepository.deleteContacts(contactIds.toList())
                _selectedIds.update { it - contactIds }
            } catch (error: SecurityException) {
                onDeleteFailed(error)
            } catch (error: IllegalArgumentException) {
                onDeleteFailed(error)
            } catch (error: SQLiteException) {
                onDeleteFailed(error)
            } catch (error: ContentException) {
                onDeleteFailed(error)
            }
        }
    }

    fun onCall(number: String) {
        viewModelScope.launch {
            try {
                callNumber(number)
            } catch (error: SecurityException) {
                onCallFailed(error)
            } catch (error: IllegalArgumentException) {
                onCallFailed(error)
            } catch (error: TelephonyUnavailableException) {
                onCallFailed(error)
            }
        }
    }

    fun onSwipeActionNotSet() {
        message.value = UserMessage.SWIPE_ACTION_NOT_SET
    }

    fun onMessageShown() {
        message.value = null
    }

    private fun retainSelected(contacts: List<Contact>) = _selectedIds.update { selectedIds ->
        selectedIds intersect contacts.map { it.id }.toSet()
    }

    private fun onDeleteFailed(error: Exception) {
        Log.e(TAG, "Failed deleting contacts", error)
        message.value = UserMessage.CONTACT_DELETION_FAILED
    }

    private fun onCallFailed(error: Exception) {
        Log.e(TAG, "Failed calling from contacts", error)
        message.value = UserMessage.CALL_FAILED
    }

    private companion object {
        const val TAG = "ContactsViewModel"
    }
}
