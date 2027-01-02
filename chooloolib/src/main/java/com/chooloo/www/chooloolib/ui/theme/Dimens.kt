package com.chooloo.www.chooloolib.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp

object Spacing {
    val ExtraSmall = 4.dp
    val Small = 8.dp
    val Medium = 16.dp
    val Large = 24.dp
    val ExtraLarge = 32.dp
    val Page = 12.dp
    val Screen = PaddingValues(start = Page, end = Page, top = Medium)
}

object Sizes {
    val AvatarSmall = 44.dp
    val AvatarLarge = 96.dp
    val AvatarCall = 136.dp
    val Bar = 64.dp
    val NavigationBarMax = 360.dp
    val Button = 56.dp
    val ButtonLarge = 72.dp
    val KeypadKey = 80.dp
    val KeypadKeyMin = 48.dp
    val KeypadPaneMin = ButtonLarge + (Button + Spacing.Medium) * 2
    val KeypadHintIcon = 14.dp
    val KeypadHintKeyMin = 64.dp
    val CompactListItem = 64.dp
    val FloatingBarInset = Bar + Spacing.Medium * 2
    val SwipeThreshold = 72.dp
    val SwipeTravel = 96.dp
    val SwipeTravelMin = 40.dp
    val CallTileMin = 88.dp
    val CallTileIcon = 24.dp
}
