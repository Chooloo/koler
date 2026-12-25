package com.chooloo.www.chooloolib.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.chooloo.www.chooloolib.domain.enum.ContactOrder
import com.chooloo.www.chooloolib.domain.enum.Page
import com.chooloo.www.chooloolib.domain.enum.SwipeAction
import com.chooloo.www.chooloolib.domain.enum.ThemeMode
import com.chooloo.www.chooloolib.domain.model.Settings
import com.chooloo.www.chooloolib.domain.repository.PreferenceRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Singleton
class PreferenceRepositoryImpl @Inject constructor(private val dataStore: DataStore<Preferences>) :
    PreferenceRepository {
    override val settings: Flow<Settings> = dataStore.data
        .map { preferences ->
            val defaults = Settings()
            Settings(
                defaultPage = enumOf(preferences, DEFAULT_PAGE, PAGE_KEYS) ?: defaults.defaultPage,
                themeMode =
                    enumOf(preferences, THEME_MODE, THEME_MODE_KEYS) ?: defaults.themeMode,
                isPureBlackEnabled = preferences[PURE_BLACK] ?: defaults.isPureBlackEnabled,
                contactOrder = enumOf(preferences, CONTACT_ORDER, CONTACT_ORDER_KEYS)
                    ?: defaults.contactOrder,
                isGroupRecentsEnabled =
                    preferences[GROUP_RECENTS] ?: defaults.isGroupRecentsEnabled,
                isTapToCallEnabled = preferences[TAP_TO_CALL] ?: defaults.isTapToCallEnabled,
                isDialpadTonesEnabled =
                    preferences[DIALPAD_TONES] ?: defaults.isDialpadTonesEnabled,
                isDialpadVibrateEnabled =
                    preferences[DIALPAD_VIBRATE] ?: defaults.isDialpadVibrateEnabled,
                isSwipeToAnswerEnabled =
                    preferences[SWIPE_TO_ANSWER] ?: defaults.isSwipeToAnswerEnabled,
                isNumberHidden = preferences[NUMBER_HIDDEN] ?: defaults.isNumberHidden,
                isCallerPhotoFullScreen =
                    preferences[CALLER_PHOTO_FULL_SCREEN] ?: defaults.isCallerPhotoFullScreen,
                isContactFilterCustom =
                    preferences[CONTACT_FILTER_CUSTOM] ?: defaults.isContactFilterCustom,
                swipeEndAction = enumOf(preferences, SWIPE_END_ACTION, SWIPE_ACTION_KEYS)
                    ?: defaults.swipeEndAction,
                swipeStartAction = enumOf(preferences, SWIPE_START_ACTION, SWIPE_ACTION_KEYS)
                    ?: defaults.swipeStartAction,
            )
        }
        .distinctUntilChanged()

    override suspend fun setDefaultPage(page: Page) = set(DEFAULT_PAGE, PAGE_KEYS.getValue(page))

    override suspend fun setThemeMode(themeMode: ThemeMode) =
        set(THEME_MODE, THEME_MODE_KEYS.getValue(themeMode))

    override suspend fun setIsPureBlackEnabled(isEnabled: Boolean) = set(PURE_BLACK, isEnabled)

    override suspend fun setContactOrder(contactOrder: ContactOrder) =
        set(CONTACT_ORDER, CONTACT_ORDER_KEYS.getValue(contactOrder))

    override suspend fun setIsGroupRecentsEnabled(isEnabled: Boolean) =
        set(GROUP_RECENTS, isEnabled)

    override suspend fun setIsTapToCallEnabled(isEnabled: Boolean) = set(TAP_TO_CALL, isEnabled)

    override suspend fun setIsDialpadTonesEnabled(isEnabled: Boolean) =
        set(DIALPAD_TONES, isEnabled)

    override suspend fun setIsDialpadVibrateEnabled(isEnabled: Boolean) =
        set(DIALPAD_VIBRATE, isEnabled)

    override suspend fun setIsSwipeToAnswerEnabled(isEnabled: Boolean) =
        set(SWIPE_TO_ANSWER, isEnabled)

    override suspend fun setIsNumberHidden(isHidden: Boolean) = set(NUMBER_HIDDEN, isHidden)

    override suspend fun setIsCallerPhotoFullScreen(isFullScreen: Boolean) =
        set(CALLER_PHOTO_FULL_SCREEN, isFullScreen)

    override suspend fun setIsContactFilterCustom(isCustom: Boolean) =
        set(CONTACT_FILTER_CUSTOM, isCustom)

    override suspend fun setSwipeEndAction(action: SwipeAction) =
        set(SWIPE_END_ACTION, SWIPE_ACTION_KEYS.getValue(action))

    override suspend fun setSwipeStartAction(action: SwipeAction) =
        set(SWIPE_START_ACTION, SWIPE_ACTION_KEYS.getValue(action))

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private fun <T : Enum<T>> enumOf(
        preferences: Preferences,
        key: Preferences.Key<String>,
        keys: Map<T, String>,
    ): T? = preferences[key]?.let { stored -> keys.entries.firstOrNull { it.value == stored }?.key }

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PURE_BLACK = booleanPreferencesKey("pure_black")
        val DEFAULT_PAGE = stringPreferencesKey("default_page")
        val CONTACT_ORDER = stringPreferencesKey("contact_order")
        val GROUP_RECENTS = booleanPreferencesKey("group_recents")
        val TAP_TO_CALL = booleanPreferencesKey("tap_to_call")
        val DIALPAD_TONES = booleanPreferencesKey("dialpad_tones")
        val DIALPAD_VIBRATE = booleanPreferencesKey("dialpad_vibrate")
        val SWIPE_TO_ANSWER = booleanPreferencesKey("swipe_to_answer")
        val NUMBER_HIDDEN = booleanPreferencesKey("number_hidden")
        val CALLER_PHOTO_FULL_SCREEN = booleanPreferencesKey("caller_photo_full_screen")
        val CONTACT_FILTER_CUSTOM = booleanPreferencesKey("contact_filter_custom")
        val SWIPE_END_ACTION = stringPreferencesKey("swipe_end_action")
        val SWIPE_START_ACTION = stringPreferencesKey("swipe_start_action")

        val PAGE_KEYS = mapOf(
            Page.DIALER to "dialer",
            Page.CONTACTS to "contacts",
            Page.RECENTS to "recents",
        )
        val THEME_MODE_KEYS = mapOf(
            ThemeMode.SYSTEM to "system",
            ThemeMode.LIGHT to "light",
            ThemeMode.DARK to "dark",
        )
        val CONTACT_ORDER_KEYS = mapOf(
            ContactOrder.FIRST_NAME to "first_name",
            ContactOrder.LAST_NAME to "last_name",
        )
        val SWIPE_ACTION_KEYS = mapOf(
            SwipeAction.OFF to "off",
            SwipeAction.CALL to "call",
            SwipeAction.MESSAGE to "message",
        )
    }
}
