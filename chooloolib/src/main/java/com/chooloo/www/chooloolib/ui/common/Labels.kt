package com.chooloo.www.chooloolib.ui.common

import androidx.annotation.StringRes
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.domain.enum.ContactOrder
import com.chooloo.www.chooloolib.domain.enum.Page
import com.chooloo.www.chooloolib.domain.enum.RecentPresentation
import com.chooloo.www.chooloolib.domain.enum.RecentType
import com.chooloo.www.chooloolib.domain.enum.SwipeAction
import com.chooloo.www.chooloolib.domain.enum.ThemeMode

object Labels {
    @StringRes
    fun titleRes(themeMode: ThemeMode): Int = when (themeMode) {
        ThemeMode.SYSTEM -> R.string.theme_mode_system
        ThemeMode.LIGHT -> R.string.theme_mode_light
        ThemeMode.DARK -> R.string.theme_mode_dark
    }

    @StringRes
    fun titleRes(contactOrder: ContactOrder): Int = when (contactOrder) {
        ContactOrder.FIRST_NAME -> R.string.contact_order_first_name
        ContactOrder.LAST_NAME -> R.string.contact_order_last_name
    }

    @StringRes
    fun titleRes(page: Page): Int = when (page) {
        Page.DIALER -> R.string.dialer
        Page.CONTACTS -> R.string.contacts
        Page.RECENTS -> R.string.recents
    }

    @StringRes
    fun titleRes(swipeAction: SwipeAction): Int = when (swipeAction) {
        SwipeAction.NOT_SET -> R.string.swipe_action_not_set
        SwipeAction.OFF -> R.string.swipe_action_off
        SwipeAction.CALL -> R.string.action_call
        SwipeAction.MESSAGE -> R.string.action_message
    }

    @StringRes
    fun fallbackNameRes(presentation: RecentPresentation): Int? = when (presentation) {
        RecentPresentation.ALLOWED -> null
        RecentPresentation.RESTRICTED -> R.string.caller_restricted
        RecentPresentation.PAYPHONE -> R.string.caller_payphone
        RecentPresentation.UNKNOWN -> R.string.caller_unknown
    }

    @StringRes
    fun descriptionRes(type: RecentType): Int = when (type) {
        RecentType.INCOMING -> R.string.cd_recent_incoming
        RecentType.OUTGOING -> R.string.cd_recent_outgoing
        RecentType.MISSED -> R.string.cd_recent_missed
        RecentType.VOICEMAIL -> R.string.cd_recent_voicemail
        RecentType.REJECTED -> R.string.cd_recent_rejected
        RecentType.BLOCKED -> R.string.cd_recent_blocked
        RecentType.UNKNOWN -> R.string.cd_recent_unknown
    }
}
