package com.chooloo.www.chooloolib.ui.preferences

import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chooloo.www.chooloolib.domain.enum.ContactOrder
import com.chooloo.www.chooloolib.domain.enum.Page
import com.chooloo.www.chooloolib.domain.enum.SwipeAction
import com.chooloo.www.chooloolib.domain.enum.ThemeMode
import com.chooloo.www.chooloolib.domain.model.ContactAccount
import com.chooloo.www.chooloolib.domain.model.ContentException
import com.chooloo.www.chooloolib.domain.model.Settings
import com.chooloo.www.chooloolib.domain.repository.ContactRepository
import com.chooloo.www.chooloolib.domain.repository.PreferenceRepository
import com.chooloo.www.chooloolib.domain.repository.RecentRepository
import com.chooloo.www.chooloolib.ui.common.UserMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class PreferencesViewModel @Inject constructor(
    private val contactRepository: ContactRepository,
    private val recentRepository: RecentRepository,
    private val preferenceRepository: PreferenceRepository,
) : ViewModel() {
    val settings: StateFlow<Settings?> =
        preferenceRepository.settings.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            null,
        )

    val contactAccounts: StateFlow<List<ContactAccount>> = contactRepository.accounts()
        .catch {
            Log.e(TAG, "Failed loading contact accounts", it)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _message = MutableStateFlow<UserMessage?>(null)
    val message: StateFlow<UserMessage?> = _message.asStateFlow()

    fun onDefaultPage(page: Page) = update { setDefaultPage(page) }

    fun onThemeMode(themeMode: ThemeMode) = update { setThemeMode(themeMode) }

    fun onIsPureBlackEnabled(isEnabled: Boolean) = update { setIsPureBlackEnabled(isEnabled) }

    fun onContactOrder(contactOrder: ContactOrder) = update { setContactOrder(contactOrder) }

    fun onIsGroupRecentsEnabled(isEnabled: Boolean) = update { setIsGroupRecentsEnabled(isEnabled) }

    fun onIsTapToCallEnabled(isEnabled: Boolean) = update { setIsTapToCallEnabled(isEnabled) }

    fun onIsDialpadTonesEnabled(isEnabled: Boolean) = update { setIsDialpadTonesEnabled(isEnabled) }

    fun onIsDialpadVibrateEnabled(isEnabled: Boolean) = update {
        setIsDialpadVibrateEnabled(isEnabled)
    }

    fun onIsSwipeToAnswerEnabled(isEnabled: Boolean) = update {
        setIsSwipeToAnswerEnabled(isEnabled)
    }

    fun onSwipeEndAction(action: SwipeAction) = update { setSwipeEndAction(action) }

    fun onSwipeStartAction(action: SwipeAction) = update { setSwipeStartAction(action) }

    fun onIsNumberHidden(isHidden: Boolean) = update { setIsNumberHidden(isHidden) }

    fun onIsCallerPhotoFullScreen(isFullScreen: Boolean) =
        update { setIsCallerPhotoFullScreen(isFullScreen) }

    fun onIsContactFilterCustom(isCustom: Boolean) = update { setIsContactFilterCustom(isCustom) }

    fun onIsContactAccountVisible(account: ContactAccount, isVisible: Boolean) {
        viewModelScope.launch {
            try {
                contactRepository.setIsAccountVisible(account, isVisible)
            } catch (error: SecurityException) {
                onAccountVisibilityFailed(error)
            } catch (error: IllegalArgumentException) {
                onAccountVisibilityFailed(error)
            } catch (error: SQLiteException) {
                onAccountVisibilityFailed(error)
            } catch (error: ContentException) {
                onAccountVisibilityFailed(error)
            }
        }
    }

    fun onClearRecentsClick() {
        viewModelScope.launch {
            try {
                recentRepository.deleteAllRecents()
            } catch (error: SecurityException) {
                onClearRecentsFailed(error)
            } catch (error: IllegalArgumentException) {
                onClearRecentsFailed(error)
            } catch (error: SQLiteException) {
                onClearRecentsFailed(error)
            }
        }
    }

    fun onMessageShown() {
        _message.value = null
    }

    private fun onAccountVisibilityFailed(error: Exception) {
        Log.e(TAG, "Failed changing contact account visibility", error)
        _message.value = UserMessage.CONTACT_ACCOUNT_VISIBILITY_FAILED
    }

    private fun onClearRecentsFailed(error: Exception) {
        Log.e(TAG, "Failed clearing recents", error)
        _message.value = UserMessage.CLEAR_RECENTS_FAILED
    }

    private fun update(change: suspend PreferenceRepository.() -> Unit) {
        viewModelScope.launch { preferenceRepository.change() }
    }

    private companion object {
        const val TAG = "PreferencesViewModel"
    }
}
