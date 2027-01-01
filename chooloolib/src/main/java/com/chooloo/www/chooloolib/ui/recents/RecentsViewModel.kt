package com.chooloo.www.chooloolib.ui.recents

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chooloo.www.chooloolib.domain.model.Recent
import com.chooloo.www.chooloolib.domain.model.TelephonyUnavailableException
import com.chooloo.www.chooloolib.domain.repository.NumberLabelRepository
import com.chooloo.www.chooloolib.domain.repository.PreferenceRepository
import com.chooloo.www.chooloolib.domain.repository.RecentRepository
import com.chooloo.www.chooloolib.domain.repository.SpamRepository
import com.chooloo.www.chooloolib.domain.usecase.CallNumber
import com.chooloo.www.chooloolib.ui.common.ListUiState
import com.chooloo.www.chooloolib.ui.common.LoadingState
import com.chooloo.www.chooloolib.ui.common.UserMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RecentsViewModel @Inject constructor(
    private val recentRepository: RecentRepository,
    private val spamRepository: SpamRepository,
    private val numberLabelRepository: NumberLabelRepository,
    private val callNumber: CallNumber,
    preferenceRepository: PreferenceRepository,
) : ViewModel() {
    data class UiState(
        val items: List<Recent> = emptyList(),
        val loadingState: LoadingState = LoadingState.LOADING,
        val isGroupRecentsEnabled: Boolean = false,
        val isTapToCallEnabled: Boolean = false,
        val message: UserMessage? = null,
    )

    private val filter = MutableStateFlow("")
    private val message = MutableStateFlow<UserMessage?>(null)

    val uiState: StateFlow<UiState> = combine(
        filter.flatMapLatest { ListUiState.from(recentRepository.recents(it), TAG) },
        preferenceRepository.settings,
        message,
    ) { list, settings, message ->
        UiState(
            items = list.items,
            loadingState = list.loadingState,
            isGroupRecentsEnabled = settings.isGroupRecentsEnabled,
            isTapToCallEnabled = settings.isTapToCallEnabled,
            message = message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    fun onFilterChanged(filter: String) {
        this.filter.value = filter
    }

    fun onCallClick(number: String) {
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

    fun onSpamToggled(recent: Recent) {
        viewModelScope.launch {
            try {
                if (recent.isSpam) {
                    spamRepository.unmark(recent.number)
                } else {
                    spamRepository.mark(recent.number)
                }
            } catch (error: IOException) {
                Log.e(TAG, "Failed changing spam status", error)
                message.value = UserMessage.SPAM_CHANGE_FAILED
            }
        }
    }

    fun onDeleteConfirmed(recentIds: List<Long>) {
        viewModelScope.launch {
            try {
                recentRepository.deleteRecents(recentIds)
            } catch (error: SecurityException) {
                onDeleteFailed(error)
            } catch (error: IllegalArgumentException) {
                onDeleteFailed(error)
            } catch (error: SQLiteException) {
                onDeleteFailed(error)
            }
        }
    }

    fun onLabelSaved(number: String, label: String) {
        val singleLineLabel = label.lines().joinToString(" ").trim()
        viewModelScope.launch {
            try {
                if (singleLineLabel.isEmpty()) {
                    numberLabelRepository.removeLabel(number)
                } else {
                    numberLabelRepository.setLabel(number, singleLineLabel)
                }
            } catch (error: IOException) {
                Log.e(TAG, "Failed changing number label", error)
                message.value = UserMessage.NUMBER_LABEL_CHANGE_FAILED
            }
        }
    }

    fun onMessageShown() {
        message.value = null
    }

    private fun onCallFailed(error: Exception) {
        Log.e(TAG, "Call failed", error)
        message.value = UserMessage.CALL_FAILED
    }

    private fun onDeleteFailed(error: Exception) {
        Log.e(TAG, "Failed deleting recents", error)
        message.value = UserMessage.DELETE_RECENTS_FAILED
    }

    companion object {
        const val MAX_LABEL_LENGTH = 40
        private const val TAG = "RecentsViewModel"
    }
}
