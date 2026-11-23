package com.chooloo.www.chooloolib.ui.dialpad

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chooloo.www.chooloolib.domain.model.TelephonyUnavailableException
import com.chooloo.www.chooloolib.domain.repository.AudioRepository
import com.chooloo.www.chooloolib.domain.repository.PreferenceRepository
import com.chooloo.www.chooloolib.domain.repository.RecentRepository
import com.chooloo.www.chooloolib.domain.repository.TelecomRepository
import com.chooloo.www.chooloolib.domain.usecase.CallNumber
import com.chooloo.www.chooloolib.ui.common.UserMessage
import com.chooloo.www.chooloolib.ui.theme.Layout
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

@HiltViewModel
class DialpadViewModel @Inject constructor(
    private val audioRepository: AudioRepository,
    private val recentRepository: RecentRepository,
    private val telecomRepository: TelecomRepository,
    private val preferenceRepository: PreferenceRepository,
    private val callNumber: CallNumber,
) : ViewModel() {
    data class UiState(
        val input: DialpadInput = DialpadInput(),
        val isNumberHidden: Boolean = false,
        val message: UserMessage? = null,
    ) {
        val isHiddenCallOffered: Boolean get() = !isNumberHidden && input.text.isNotEmpty()
    }

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferenceRepository.settings.collect { settings ->
                _uiState.update { it.copy(isNumberHidden = settings.isNumberHidden) }
            }
        }
    }

    fun setNumber(number: String) {
        onInputChange(DialpadInput(number))
    }

    fun onInputChange(input: DialpadInput) {
        val text = input.text.filter(::isDialable)
        val cursor = input.text.take(input.selectionEnd).count(::isDialable)
        val accepted = if (text == input.text) input else DialpadInput(text, cursor)
        _uiState.update { it.copy(input = accepted) }
    }

    fun onCallClick() {
        val value = _uiState.value.input.text
        launchCatching {
            if (value.isNotEmpty()) {
                callNumber(value)
            } else {
                recentRepository.lastOutgoingNumber()?.let(::setNumber)
            }
        }
    }

    fun onCallHiddenClick() {
        val value = _uiState.value.input.text
        if (value.isEmpty()) return
        launchCatching { telecomRepository.callNumber(value, hidden = true) }
    }

    fun onDeleteClick() {
        _uiState.update { it.copy(input = it.input.deleteBackward()) }
    }

    fun onDeleteLongClick() {
        clear()
    }

    fun onOpen() {
        clear()
    }

    fun onKeyClick(key: Char) {
        viewModelScope.launch {
            val settings = preferenceRepository.settings.first()
            if (settings.isDialpadTonesEnabled) audioRepository.playTone(key)
            if (settings.isDialpadVibrateEnabled) audioRepository.vibrate()
        }
        val state = _uiState.updateAndGet { it.copy(input = it.input.replaceSelection("$key")) }
        viewModelScope.launch {
            try {
                telecomRepository.handleSecretCode(state.input.text)
            } catch (error: SecurityException) {
                Log.e(TAG, "Secret code failed", error)
            }
        }
    }

    fun onKeyLongClick(key: Char) {
        when (key) {
            Layout.PLUS_KEY -> _uiState.update { it.copy(input = it.input.replaceSelection("+")) }
            Layout.VOICEMAIL_KEY -> launchCatching { telecomRepository.callVoicemail() }
        }
    }

    fun onMessageShown() {
        _uiState.update { it.copy(message = null) }
    }

    private fun launchCatching(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (error: SecurityException) {
                onCallFailed(error)
            } catch (error: IllegalArgumentException) {
                onCallFailed(error)
            } catch (error: SQLiteException) {
                onCallFailed(error)
            } catch (error: TelephonyUnavailableException) {
                onCallFailed(error)
            }
        }
    }

    private fun onCallFailed(error: Exception) {
        Log.e(TAG, "Call failed", error)
        _uiState.update { it.copy(message = UserMessage.CALL_FAILED) }
    }

    private fun clear() {
        _uiState.update { it.copy(input = DialpadInput()) }
    }

    private companion object {
        const val TAG = "DialpadViewModel"

        fun isDialable(char: Char) = char.isDigit() || char in "+#*"
    }
}
