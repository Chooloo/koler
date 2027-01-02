package com.chooloo.www.koler.ui.call

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.chooloo.www.chooloolib.ui.theme.Corners
import com.chooloo.www.chooloolib.ui.theme.Motion
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing
import com.chooloo.www.chooloolib.ui.theme.pressScale

@Composable
fun CallTile(action: CallAction, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val colors = if (action.isActive) {
        IconButtonDefaults.filledIconButtonColors()
    } else {
        IconButtonDefaults.filledTonalIconButtonColors()
    }
    val contentColor = if (action.isEnabled) colors.contentColor else colors.disabledContentColor
    val containerColor = animateColorAsState(
        targetValue = if (action.isEnabled) {
            colors.containerColor
        } else {
            colors.disabledContainerColor
        },
        animationSpec = Motion.settle(),
        label = "tileColor",
    )
    val corner = animateDpAsState(
        targetValue = if (action.isActive) Corners.CallTileActive else Corners.CallTile,
        animationSpec = Motion.move(),
        label = "tileCorner",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(
            Spacing.ExtraSmall,
            Alignment.CenterVertically,
        ),
        modifier = modifier
            .pressScale(interactionSource)
            .graphicsLayer {
                shape = RoundedCornerShape(corner.value)
                clip = true
            }
            .drawBehind { drawRect(containerColor.value) }
            .then(tileClick(action, contentColor, interactionSource, onClick))
            .heightIn(min = Sizes.CallTileMin)
            .padding(horizontal = Spacing.ExtraSmall, vertical = Spacing.Small),
    ) {
        Icon(
            imageVector = action.type.icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(Sizes.CallTileIcon),
        )
        Text(
            text = stringResource(action.type.labelRes),
            style = MaterialTheme.typography.labelLarge.copy(hyphens = Hyphens.Auto),
            color = contentColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun tileClick(
    action: CallAction,
    contentColor: Color,
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit,
): Modifier {
    val haptics = LocalHapticFeedback.current
    val indication = ripple(color = contentColor)
    if (!action.isToggle) {
        return Modifier.clickable(
            interactionSource = interactionSource,
            indication = indication,
            enabled = action.isEnabled,
            role = Role.Button,
            onClick = onClick,
        )
    }
    return Modifier.toggleable(
        value = action.isActive,
        interactionSource = interactionSource,
        indication = indication,
        enabled = action.isEnabled,
        role = Role.Switch,
        onValueChange = { isOn ->
            haptics.performHapticFeedback(
                if (isOn) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
            )
            onClick()
        },
    )
}
