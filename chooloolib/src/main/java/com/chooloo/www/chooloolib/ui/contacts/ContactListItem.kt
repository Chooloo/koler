package com.chooloo.www.chooloolib.ui.contacts

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.domain.enum.SwipeAction
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.ui.common.Labels
import com.chooloo.www.chooloolib.ui.common.forceLtr
import com.chooloo.www.chooloolib.ui.components.Avatar
import com.chooloo.www.chooloolib.ui.components.list.ListItem
import com.chooloo.www.chooloolib.ui.components.list.ListMenuItem
import com.chooloo.www.chooloolib.ui.theme.Colors
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
fun ContactListItem(
    contact: Contact,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    menuItems: List<ListMenuItem>,
    modifier: Modifier = Modifier,
    swipeEndAction: SwipeAction = SwipeAction.OFF,
    swipeStartAction: SwipeAction = SwipeAction.OFF,
    onSwipe: (SwipeAction) -> Unit = {},
) {
    if (swipeEndAction == SwipeAction.OFF && swipeStartAction == SwipeAction.OFF) {
        ContactRow(contact, isSelected, onClick, menuItems, modifier)
        return
    }
    SwipeableRow(swipeEndAction, swipeStartAction, onSwipe, modifier) { rowModifier ->
        ContactRow(contact, isSelected, onClick, menuItems, rowModifier)
    }
}

@Composable
private fun ContactRow(
    contact: Contact,
    isSelected: Boolean,
    onClick: () -> Unit,
    menuItems: List<ListMenuItem>,
    modifier: Modifier,
) {
    ListItem(
        modifier = modifier
            .heightIn(min = Sizes.CompactListItem)
            .semantics { if (isSelected) selected = true },
        subtitle = contact.number?.forceLtr(),
        title = contact.name ?: stringResource(id = R.string.contact_unknown_name),
        onClick = onClick,
        menuItems = menuItems,
        startContainer = {
            if (isSelected) {
                SelectedMark()
            } else {
                Avatar(name = contact.name, photoUri = contact.photoUri, size = Sizes.AvatarSmall)
            }
        },
    )
}

@Composable
private fun SwipeableRow(
    endAction: SwipeAction,
    startAction: SwipeAction,
    onSwipe: (SwipeAction) -> Unit,
    modifier: Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    val currentOnSwipe by rememberUpdatedState(onSwipe)
    val threshold = with(LocalDensity.current) { Sizes.SwipeThreshold.toPx() }
    val state = rememberSwipeToDismissBoxState(positionalThreshold = { threshold })
    val scope = rememberCoroutineScope()
    val accessibilityActions = listOf(endAction, startAction)
        .filter { it == SwipeAction.CALL || it == SwipeAction.MESSAGE }
        .distinct()
        .map { action ->
            CustomAccessibilityAction(stringResource(Labels.titleRes(action))) {
                currentOnSwipe(action)
                true
            }
        }

    SwipeToDismissBox(
        state = state,
        modifier = modifier.pointerInput(threshold, endAction, startAction) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                } while (event.changes.any { it.pressed })
                if (abs(state.requireOffset()) < threshold) return@awaitEachGesture
                when (state.dismissDirection) {
                    SwipeToDismissBoxValue.StartToEnd -> currentOnSwipe(endAction)
                    SwipeToDismissBoxValue.EndToStart -> currentOnSwipe(startAction)
                    SwipeToDismissBoxValue.Settled -> Unit
                }
            }
        },
        enableDismissFromStartToEnd = endAction != SwipeAction.OFF,
        enableDismissFromEndToStart = startAction != SwipeAction.OFF,
        onDismiss = { scope.launch { state.reset() } },
        backgroundContent = {
            when (state.dismissDirection) {
                SwipeToDismissBoxValue.StartToEnd -> SwipeBackground(endAction, Arrangement.Start)
                SwipeToDismissBoxValue.EndToStart -> SwipeBackground(startAction, Arrangement.End)
                SwipeToDismissBoxValue.Settled -> Unit
            }
        },
    ) {
        Box(
            modifier = Modifier.background(
                MaterialTheme.colorScheme.background,
                MaterialTheme.shapes.extraLarge,
            ),
        ) {
            content(
                Modifier.semantics {
                    if (accessibilityActions.isNotEmpty()) customActions = accessibilityActions
                },
            )
        }
    }
}

@Composable
private fun SwipeBackground(action: SwipeAction, arrangement: Arrangement.Horizontal) {
    val containerColor = when (action) {
        SwipeAction.CALL -> Colors.CallAccept
        SwipeAction.MESSAGE -> MaterialTheme.colorScheme.primary
        SwipeAction.NOT_SET, SwipeAction.OFF -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when (action) {
        SwipeAction.CALL -> Colors.OnCall
        SwipeAction.MESSAGE -> MaterialTheme.colorScheme.onPrimary
        SwipeAction.NOT_SET, SwipeAction.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val icon = when (action) {
        SwipeAction.CALL -> Icons.Rounded.Call
        SwipeAction.MESSAGE -> Icons.AutoMirrored.Rounded.Message
        SwipeAction.NOT_SET, SwipeAction.OFF -> Icons.Rounded.Settings
    }

    Row(
        horizontalArrangement = arrangement,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxSize()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(containerColor)
            .padding(horizontal = Spacing.Large),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = contentColor)
        Spacer(modifier = Modifier.width(Spacing.Small))
        Text(
            text = stringResource(Labels.titleRes(action)),
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
        )
    }
}

@Composable
private fun SelectedMark() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(Sizes.AvatarSmall)
            .background(MaterialTheme.colorScheme.primary, CircleShape),
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }
}
