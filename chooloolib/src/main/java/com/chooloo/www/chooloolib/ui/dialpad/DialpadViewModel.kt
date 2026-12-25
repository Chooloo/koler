package com.chooloo.www.chooloolib.ui.dialpad

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.domain.model.TelephonyUnavailableException
import com.chooloo.www.chooloolib.domain.repository.AudioRepository
import com.chooloo.www.chooloolib.domain.repository.ContactRepository
import com.chooloo.www.chooloolib.domain.repository.PreferenceRepository
import com.chooloo.www.chooloolib.domain.repository.RecentRepository
import com.chooloo.www.chooloolib.domain.repository.TelecomRepository
import com.chooloo.www.chooloolib.domain.usecase.CallNumber
import com.chooloo.www.chooloolib.ui.common.UserMessage
import com.chooloo.www.chooloolib.ui.theme.Layout
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.Normalizer
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DialpadViewModel @Inject constructor(
    private val audioRepository: AudioRepository,
    private val contactRepository: ContactRepository,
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

    private data class KeypadContact(
        val contact: Contact,
        val words: List<String>,
        val numbers: List<String>,
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    val suggestions: StateFlow<List<Contact>> = combine(
        _uiState.map { it.input.text }.distinctUntilChanged(),
        preferenceRepository.settings
            .map { it.isContactFilterCustom }
            .distinctUntilChanged()
            .flatMapLatest(contactRepository::phoneContacts)
            .map { contacts -> contacts.map(::keypadContact) }
            .catch { error ->
                Log.e(TAG, "Failed loading suggestions", error)
                emit(emptyList())
            },
    ) { text, contacts -> contacts.filter { matches(it, text) }.map(KeypadContact::contact) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            preferenceRepository.settings.collect { settings ->
                _uiState.update { it.copy(isNumberHidden = settings.isNumberHidden) }
            }
        }
    }

    fun setNumber(number: String) {
        onInputChange(DialpadInput(number.replace(URI_PARAMETERS, "")))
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

    fun onSuggestionClick(contact: Contact) {
        contact.number?.let(::setNumber)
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

        val LETTER_KEYS = mapOf(
            '2' to "abc",
            '3' to "def",
            '4' to "ghi",
            '5' to "jkl",
            '6' to "mno",
            '7' to "pqrs",
            '8' to "tuv",
            '9' to "wxyz",
        ).flatMap { (key, letters) -> letters.map { it to key } }.toMap()
        val WORD_SEPARATOR = Regex("[^\\p{L}\\p{N}]+")
        val COMBINING_MARKS = Regex("\\p{Mn}+")

        // RFC 3966 parameters such as ";ext=89", which are not part of the number to dial.
        val URI_PARAMETERS = Regex(";[A-Za-z-]+=.*")

        fun isDialable(char: Char) = char.isDigit() || char in "+#*,;"

        fun keypadContact(contact: Contact) = KeypadContact(
            contact = contact,
            words = keypadWords(contact.name.orEmpty()),
            numbers = (listOfNotNull(contact.number) + contact.otherNumbers)
                .map { it.filter(Char::isDigit) },
        )

        fun matches(keypadContact: KeypadContact, text: String): Boolean {
            val digits = text.filter(Char::isDigit)
            if (digits.isEmpty()) return false
            val isNameMatch = digits == text && keypadContact.words.any { it.startsWith(digits) }
            return isNameMatch || keypadContact.numbers.any { digits in it }
        }

        fun keypadWords(name: String): List<String> =
            Normalizer.normalize(name, Normalizer.Form.NFD)
                .replace(COMBINING_MARKS, "")
                .lowercase()
                .split(WORD_SEPARATOR)
                .map { word -> word.map { LETTER_KEYS[it] ?: it }.joinToString("") }
    }
}
