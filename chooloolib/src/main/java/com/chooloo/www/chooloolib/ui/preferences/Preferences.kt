package com.chooloo.www.chooloolib.ui.preferences

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AccountBox
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwipeVertical
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.domain.enum.ContactOrder
import com.chooloo.www.chooloolib.domain.enum.Page
import com.chooloo.www.chooloolib.domain.enum.SwipeAction
import com.chooloo.www.chooloolib.domain.enum.ThemeMode
import com.chooloo.www.chooloolib.domain.model.ContactAccount
import com.chooloo.www.chooloolib.ui.common.Labels
import com.chooloo.www.chooloolib.ui.components.list.ItemList

private enum class PreferenceSection(@StringRes val titleRes: Int) {
    APPEARANCE(R.string.pref_section_appearance),
    DIALER(R.string.pref_section_dialer),
    BLOCKING(R.string.pref_section_blocking),
    ABOUT(R.string.pref_section_about),
}

private enum class PreferenceItem(
    val section: PreferenceSection,
    val icon: ImageVector,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int? = null,
    val isDialerOnly: Boolean = false,
) {
    THEME_MODE(PreferenceSection.APPEARANCE, Icons.Rounded.Palette, R.string.pref_title_theme_mode),
    PURE_BLACK_ENABLED(
        PreferenceSection.APPEARANCE,
        Icons.Rounded.DarkMode,
        R.string.pref_title_pure_black,
        R.string.explain_pure_black,
    ),
    CONTACT_ORDER(
        PreferenceSection.APPEARANCE,
        Icons.Rounded.SortByAlpha,
        R.string.pref_title_contact_order,
    ),
    CONTACT_FILTER(
        PreferenceSection.APPEARANCE,
        Icons.Rounded.ManageAccounts,
        R.string.pref_title_contact_filter,
    ),
    DEFAULT_PAGE(
        PreferenceSection.DIALER,
        Icons.Rounded.Home,
        R.string.pref_title_default_page,
        isDialerOnly = true,
    ),
    GROUP_RECENTS_ENABLED(
        PreferenceSection.DIALER,
        Icons.AutoMirrored.Rounded.ViewList,
        R.string.pref_title_group_recents,
        isDialerOnly = true,
    ),
    TAP_TO_CALL_ENABLED(
        PreferenceSection.DIALER,
        Icons.Rounded.TouchApp,
        R.string.pref_title_tap_to_call,
        isDialerOnly = true,
    ),
    DIALPAD_TONES_ENABLED(
        PreferenceSection.DIALER,
        Icons.Rounded.MusicNote,
        R.string.pref_title_dialpad_tones,
        isDialerOnly = true,
    ),
    DIALPAD_VIBRATE_ENABLED(
        PreferenceSection.DIALER,
        Icons.Rounded.Vibration,
        R.string.pref_title_dialpad_vibrate,
        isDialerOnly = true,
    ),
    SWIPE_TO_ANSWER_ENABLED(
        PreferenceSection.DIALER,
        Icons.Rounded.SwipeVertical,
        R.string.pref_title_swipe_to_answer,
        R.string.explain_swipe_to_answer,
        isDialerOnly = true,
    ),
    QUICK_RESPONSES(
        PreferenceSection.DIALER,
        Icons.AutoMirrored.Rounded.Message,
        R.string.pref_title_quick_responses,
        isDialerOnly = true,
    ),
    SWIPE_END_ACTION(
        PreferenceSection.DIALER,
        Icons.AutoMirrored.Rounded.ArrowForward,
        R.string.pref_title_swipe_end_action,
        isDialerOnly = true,
    ),
    SWIPE_START_ACTION(
        PreferenceSection.DIALER,
        Icons.AutoMirrored.Rounded.ArrowBack,
        R.string.pref_title_swipe_start_action,
        isDialerOnly = true,
    ),
    NUMBER_HIDDEN(
        PreferenceSection.DIALER,
        Icons.Rounded.VisibilityOff,
        R.string.pref_title_hide_number,
        R.string.explain_hide_number,
        isDialerOnly = true,
    ),
    CALLER_PHOTO_FULL_SCREEN(
        PreferenceSection.DIALER,
        Icons.Rounded.AccountBox,
        R.string.pref_title_caller_photo_full_screen,
        isDialerOnly = true,
    ),
    CLEAR_RECENTS(
        PreferenceSection.DIALER,
        Icons.Rounded.DeleteSweep,
        R.string.action_clear_recents,
        R.string.explain_clear_recents,
        isDialerOnly = true,
    ),
    MANAGE_BLOCKED(
        PreferenceSection.BLOCKING,
        Icons.Rounded.Block,
        R.string.pref_title_manage_blocked,
        isDialerOnly = true,
    ),
    RATE(PreferenceSection.ABOUT, Icons.Rounded.Star, R.string.pref_title_rate),
    EMAIL(PreferenceSection.ABOUT, Icons.Rounded.Email, R.string.pref_title_email),
    REPORT_BUGS(PreferenceSection.ABOUT, Icons.Rounded.BugReport, R.string.pref_title_report_bugs),
    DONATE(PreferenceSection.ABOUT, Icons.Rounded.Favorite, R.string.pref_title_donate),
}

@Composable
fun Preferences(
    defaultPage: Page,
    themeMode: ThemeMode,
    isPureBlackEnabled: Boolean,
    contactOrder: ContactOrder,
    isContactFilterCustom: Boolean,
    contactAccounts: List<ContactAccount>,
    isGroupRecentsEnabled: Boolean,
    isTapToCallEnabled: Boolean,
    isDialpadTonesEnabled: Boolean,
    isDialpadVibrateEnabled: Boolean,
    isSwipeToAnswerEnabled: Boolean,
    swipeEndAction: SwipeAction,
    swipeStartAction: SwipeAction,
    isNumberHidden: Boolean,
    isCallerPhotoFullScreen: Boolean,
    showDialerPreferences: Boolean,
    onDefaultPage: (Page) -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onIsPureBlackEnabled: (Boolean) -> Unit,
    onContactOrder: (ContactOrder) -> Unit,
    onIsContactFilterCustom: (Boolean) -> Unit,
    onIsContactAccountVisible: (ContactAccount, Boolean) -> Unit,
    onIsGroupRecentsEnabled: (Boolean) -> Unit,
    onIsTapToCallEnabled: (Boolean) -> Unit,
    onIsDialpadTonesEnabled: (Boolean) -> Unit,
    onIsDialpadVibrateEnabled: (Boolean) -> Unit,
    onIsSwipeToAnswerEnabled: (Boolean) -> Unit,
    onSwipeEndAction: (SwipeAction) -> Unit,
    onSwipeStartAction: (SwipeAction) -> Unit,
    onIsNumberHidden: (Boolean) -> Unit,
    onIsCallerPhotoFullScreen: (Boolean) -> Unit,
    onQuickResponsesClick: () -> Unit,
    onManageBlockedClick: () -> Unit,
    onClearRecentsClick: () -> Unit,
    onRateClick: () -> Unit,
    onEmailClick: () -> Unit,
    onReportBugsClick: () -> Unit,
    onDonateClick: () -> Unit,
) {
    val preferences = PreferenceItem.entries.filter { showDialerPreferences || !it.isDialerOnly }
    val sectionTitles = PreferenceSection.entries.associateWith { stringResource(it.titleRes) }
    val swipeActions = SwipeAction.entries - SwipeAction.NOT_SET

    ItemList(
        items = preferences,
        key = { it.name },
        header = { sectionTitles.getValue(it.section) },
        item = { preference ->
            val title = stringResource(preference.titleRes)
            val icon = preference.icon
            val description = preference.descriptionRes?.let { stringResource(it) }

            when (preference) {
                PreferenceItem.THEME_MODE -> ChoicePreferenceListItem(
                    icon = icon,
                    title = title,
                    values = ThemeMode.entries,
                    selectedValue = themeMode,
                    label = { stringResource(Labels.titleRes(it)) },
                    onValueSelected = onThemeMode,
                )

                PreferenceItem.PURE_BLACK_ENABLED ->
                    SwitchPreferenceListItem(
                        icon,
                        title,
                        isPureBlackEnabled,
                        onIsPureBlackEnabled,
                        description,
                    )

                PreferenceItem.CONTACT_ORDER -> ChoicePreferenceListItem(
                    icon = icon,
                    title = title,
                    values = ContactOrder.entries,
                    selectedValue = contactOrder,
                    label = { stringResource(Labels.titleRes(it)) },
                    onValueSelected = onContactOrder,
                )

                PreferenceItem.CONTACT_FILTER -> ContactFilterPreferenceListItem(
                    icon = icon,
                    title = title,
                    isCustom = isContactFilterCustom,
                    accounts = contactAccounts,
                    onIsCustom = onIsContactFilterCustom,
                    onIsAccountVisible = onIsContactAccountVisible,
                )

                PreferenceItem.DEFAULT_PAGE -> ChoicePreferenceListItem(
                    icon = icon,
                    title = title,
                    values = Page.entries,
                    selectedValue = defaultPage,
                    label = { stringResource(Labels.titleRes(it)) },
                    onValueSelected = onDefaultPage,
                )

                PreferenceItem.GROUP_RECENTS_ENABLED ->
                    SwitchPreferenceListItem(
                        icon,
                        title,
                        isGroupRecentsEnabled,
                        onIsGroupRecentsEnabled,
                    )

                PreferenceItem.TAP_TO_CALL_ENABLED ->
                    SwitchPreferenceListItem(
                        icon,
                        title,
                        isTapToCallEnabled,
                        onIsTapToCallEnabled,
                    )

                PreferenceItem.DIALPAD_TONES_ENABLED ->
                    SwitchPreferenceListItem(
                        icon,
                        title,
                        isDialpadTonesEnabled,
                        onIsDialpadTonesEnabled,
                    )

                PreferenceItem.DIALPAD_VIBRATE_ENABLED ->
                    SwitchPreferenceListItem(
                        icon,
                        title,
                        isDialpadVibrateEnabled,
                        onIsDialpadVibrateEnabled,
                    )

                PreferenceItem.SWIPE_TO_ANSWER_ENABLED ->
                    SwitchPreferenceListItem(
                        icon,
                        title,
                        isSwipeToAnswerEnabled,
                        onIsSwipeToAnswerEnabled,
                        description,
                    )

                PreferenceItem.QUICK_RESPONSES -> ActionPreferenceListItem(
                    icon,
                    title,
                    description,
                    onQuickResponsesClick,
                )

                PreferenceItem.SWIPE_END_ACTION -> ChoicePreferenceListItem(
                    icon = icon,
                    title = title,
                    values = swipeActions,
                    selectedValue = swipeEndAction,
                    label = { stringResource(Labels.titleRes(it)) },
                    onValueSelected = onSwipeEndAction,
                )

                PreferenceItem.SWIPE_START_ACTION -> ChoicePreferenceListItem(
                    icon = icon,
                    title = title,
                    values = swipeActions,
                    selectedValue = swipeStartAction,
                    label = { stringResource(Labels.titleRes(it)) },
                    onValueSelected = onSwipeStartAction,
                )

                PreferenceItem.NUMBER_HIDDEN ->
                    SwitchPreferenceListItem(
                        icon,
                        title,
                        isNumberHidden,
                        onIsNumberHidden,
                        description,
                    )

                PreferenceItem.CALLER_PHOTO_FULL_SCREEN ->
                    SwitchPreferenceListItem(
                        icon,
                        title,
                        isCallerPhotoFullScreen,
                        onIsCallerPhotoFullScreen,
                    )

                PreferenceItem.MANAGE_BLOCKED -> ActionPreferenceListItem(
                    icon,
                    title,
                    description,
                    onManageBlockedClick,
                )

                PreferenceItem.CLEAR_RECENTS -> ActionPreferenceListItem(
                    icon,
                    title,
                    description,
                    onClearRecentsClick,
                )

                PreferenceItem.RATE -> ActionPreferenceListItem(
                    icon,
                    title,
                    description,
                    onRateClick,
                )

                PreferenceItem.EMAIL -> ActionPreferenceListItem(
                    icon,
                    title,
                    description,
                    onEmailClick,
                )

                PreferenceItem.REPORT_BUGS -> ActionPreferenceListItem(
                    icon,
                    title,
                    description,
                    onReportBugsClick,
                )

                PreferenceItem.DONATE -> ActionPreferenceListItem(
                    icon,
                    title,
                    description,
                    onDonateClick,
                )
            }
        },
    )
}
