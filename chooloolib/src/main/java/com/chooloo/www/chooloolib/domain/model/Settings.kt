package com.chooloo.www.chooloolib.domain.model

import com.chooloo.www.chooloolib.domain.enum.ContactOrder
import com.chooloo.www.chooloolib.domain.enum.Page
import com.chooloo.www.chooloolib.domain.enum.SwipeAction
import com.chooloo.www.chooloolib.domain.enum.ThemeMode

data class Settings(
    val defaultPage: Page = Page.CONTACTS,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isPureBlackEnabled: Boolean = false,
    val contactOrder: ContactOrder = ContactOrder.FIRST_NAME,
    val isGroupRecentsEnabled: Boolean = false,
    val isTapToCallEnabled: Boolean = false,
    val isDialpadTonesEnabled: Boolean = true,
    val isDialpadVibrateEnabled: Boolean = true,
    val isSwipeToAnswerEnabled: Boolean = false,
    val isNumberHidden: Boolean = false,
    val isCallerPhotoFullScreen: Boolean = false,
    val isContactFilterCustom: Boolean = false,
    val swipeEndAction: SwipeAction = SwipeAction.NOT_SET,
    val swipeStartAction: SwipeAction = SwipeAction.NOT_SET,
)
