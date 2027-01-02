package com.chooloo.www.koler.ui.main

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chooloo.www.chooloolib.domain.enum.Page
import com.chooloo.www.chooloolib.domain.model.ContentException
import com.chooloo.www.chooloolib.domain.model.Settings
import com.chooloo.www.chooloolib.domain.model.TelecomException
import com.chooloo.www.chooloolib.domain.repository.PreferenceRepository
import com.chooloo.www.chooloolib.ui.caller.CallerTarget
import com.chooloo.www.chooloolib.ui.home.HomeSearch
import com.chooloo.www.koler.domain.enum.CallState
import com.chooloo.www.koler.domain.model.Call
import com.chooloo.www.koler.domain.repository.CallRepository
import com.chooloo.www.koler.domain.usecase.ClearMissedCalls
import com.chooloo.www.koler.domain.usecase.GetPrimaryCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class MainViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val preferenceRepository: PreferenceRepository,
    private val callRepository: CallRepository,
    private val clearMissedCalls: ClearMissedCalls,
    getPrimaryCall: GetPrimaryCall,
) : ViewModel() {
    enum class Tab { RECENTS, CONTACTS }

    data class UiState(
        val tab: Tab? = null,
        val startTab: Tab = Tab.RECENTS,
        val isDialpadOpen: Boolean = false,
        val isSearching: Boolean = false,
        val searchText: String = "",
        val selectedCaller: CallerTarget? = null,
        val isSettingsOpen: Boolean = false,
        val isNewestCallRequested: Boolean = false,
    )

    private data class TransientState(
        val selectedCaller: CallerTarget? = null,
        val isSettingsOpen: Boolean = false,
        val isNewestCallRequested: Boolean = false,
    )

    private val tab = savedStateHandle.getStateFlow<Tab?>(KEY_TAB, null)
    private val isDialpadOpen = savedStateHandle.getStateFlow(KEY_DIALPAD_OPEN, false)
    private val startTab =
        preferenceRepository.settings.map(::startTabOf).distinctUntilChanged()
    private val transientState = MutableStateFlow(TransientState())

    val search = HomeSearch(savedStateHandle)

    val uiState: StateFlow<UiState> = combine(
        tab,
        isDialpadOpen,
        search.isOpen,
        search.text,
        transientState,
    ) {
            tab,
            isDialpadOpen,
            isSearching,
            searchText,
            transient,
        ->
        UiState(
            tab = tab,
            isDialpadOpen = isDialpadOpen,
            isSearching = isSearching,
            searchText = searchText,
            selectedCaller = transient.selectedCaller,
            isSettingsOpen = transient.isSettingsOpen,
            isNewestCallRequested = transient.isNewestCallRequested,
        )
    }.combine(startTab) { state, startTab ->
        state.copy(startTab = startTab)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    val ongoingCall: StateFlow<Call?> = callRepository.calls
        .map { getPrimaryCall(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        closeDialSheetsWhenCallStarts()
        viewModelScope.launch {
            if (tab.value != null) return@launch
            val settings = preferenceRepository.settings.first()
            if (tab.value != null) return@launch
            savedStateHandle[KEY_TAB] = startTabOf(settings)
            if (settings.defaultPage == Page.DIALER && callRepository.calls.value.isEmpty()) {
                savedStateHandle[KEY_DIALPAD_OPEN] = true
            }
        }
    }

    fun onMissedCallsOpened() {
        onTabSelected(Tab.RECENTS)
        onDialpadClose()
        search.close()
        transientState.value = TransientState(isNewestCallRequested = true)
        viewModelScope.launch(NonCancellable) {
            try {
                clearMissedCalls()
            } catch (error: ContentException) {
                onClearMissedCallsFailed(error)
            } catch (error: TelecomException) {
                onClearMissedCallsFailed(error)
            }
        }
    }

    fun onNewestCallShown() {
        transientState.update { it.copy(isNewestCallRequested = false) }
    }

    fun onTabSelected(tab: Tab) {
        savedStateHandle[KEY_TAB] = tab
    }

    fun onDialpadOpen() {
        savedStateHandle[KEY_DIALPAD_OPEN] = true
    }

    fun onDialpadClose() {
        savedStateHandle[KEY_DIALPAD_OPEN] = false
    }

    fun onCallerSelected(target: CallerTarget) {
        transientState.update { it.copy(selectedCaller = target) }
    }

    fun onCallerDismiss() {
        transientState.update { it.copy(selectedCaller = null) }
    }

    fun onSettingsOpen() {
        transientState.update { it.copy(isSettingsOpen = true) }
    }

    fun onSettingsClose() {
        transientState.update { it.copy(isSettingsOpen = false) }
    }

    private fun startTabOf(settings: Settings): Tab =
        if (settings.defaultPage == Page.CONTACTS) Tab.CONTACTS else Tab.RECENTS

    private fun closeDialSheetsWhenCallStarts() {
        viewModelScope.launch {
            callRepository.calls
                .map { calls -> calls.any { it.state != CallState.INCOMING } }
                .distinctUntilChanged()
                .filter { it }
                .collect {
                    onDialpadClose()
                    onCallerDismiss()
                }
        }
    }

    private fun onClearMissedCallsFailed(error: Exception) {
        Log.e(TAG, "Failed clearing missed calls", error)
    }

    private companion object {
        const val TAG = "MainViewModel"
        const val KEY_TAB = "tab"
        const val KEY_DIALPAD_OPEN = "dialpad_open"
    }
}
