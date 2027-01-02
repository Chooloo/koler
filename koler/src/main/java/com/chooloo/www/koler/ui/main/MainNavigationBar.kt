package com.chooloo.www.koler.ui.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.ui.components.FloatingPill
import com.chooloo.www.chooloolib.ui.theme.Motion
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing
import com.chooloo.www.chooloolib.ui.theme.pressScale
import com.chooloo.www.koler.ui.main.MainViewModel.Tab
import kotlin.math.min
import kotlin.math.roundToInt

private const val PLACE_COUNT = 3
private const val CONTACTS_PLACE = 2

@Composable
fun MainNavigationBar(
    selectedTab: Tab,
    position: () -> Float,
    onTabSelected: (Tab) -> Unit,
    onDialpadClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val recents = stringResource(R.string.recents)
    val dialpad = stringResource(R.string.cd_dialpad)
    val contacts = stringResource(R.string.contacts)
    val dialpadInteractionSource = remember { MutableInteractionSource() }

    FloatingPill(
        modifier = modifier
            .widthIn(max = Sizes.NavigationBarMax)
            .fillMaxWidth(),
    ) {
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val placeWidth = maxWidth / PLACE_COUNT
            val labelStyle = fittedLabelStyle(
                labels = listOf(recents, dialpad, contacts),
                maxWidth = placeWidth - Spacing.Medium,
            )
            Box(
                modifier = Modifier
                    .offset {
                        val distance = placeWidth.toPx() * CONTACTS_PLACE
                        IntOffset(x = (position() * distance).roundToInt(), y = 0)
                    }
                    .size(placeWidth, Sizes.Button)
                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            )
            Row(modifier = Modifier.selectableGroup()) {
                TabItem(
                    icon = Icons.Rounded.History,
                    label = recents,
                    labelStyle = labelStyle,
                    isSelected = selectedTab == Tab.RECENTS,
                    onClick = { onTabSelected(Tab.RECENTS) },
                    modifier = Modifier.weight(1f),
                )
                BarItem(
                    icon = Icons.Rounded.Dialpad,
                    label = dialpad,
                    labelStyle = labelStyle,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .pressScale(dialpadInteractionSource)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(
                            role = Role.Button,
                            interactionSource = dialpadInteractionSource,
                            onClick = onDialpadClick,
                        ),
                )
                TabItem(
                    icon = Icons.Rounded.Person,
                    label = contacts,
                    labelStyle = labelStyle,
                    isSelected = selectedTab == Tab.CONTACTS,
                    onClick = { onTabSelected(Tab.CONTACTS) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun fittedLabelStyle(labels: List<String>, maxWidth: Dp): TextStyle {
    val style = MaterialTheme.typography.labelMedium
    val textMeasurer = rememberTextMeasurer()
    val widestLabel = remember(labels, style, textMeasurer) {
        labels.maxOf { label ->
            textMeasurer.measure(label, style, softWrap = false, maxLines = 1).size.width
        }
    }
    val scale = min(1f, with(LocalDensity.current) { maxWidth.toPx() } / widestLabel)
    return style.copy(
        fontSize = style.fontSize * scale,
        letterSpacing = style.letterSpacing * scale,
        lineHeight = style.lineHeight * scale,
    )
}

@Composable
private fun TabItem(
    icon: ImageVector,
    label: String,
    labelStyle: TextStyle,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = Motion.settle(),
        label = "tabContent",
    )
    BarItem(
        icon = icon,
        label = label,
        labelStyle = labelStyle,
        contentColor = contentColor,
        modifier = modifier
            .pressScale(interactionSource)
            .clip(CircleShape)
            .selectable(
                selected = isSelected,
                role = Role.Tab,
                interactionSource = interactionSource,
                onClick = onClick,
            ),
    )
}

@Composable
private fun BarItem(
    icon: ImageVector,
    label: String,
    labelStyle: TextStyle,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.height(Sizes.Button),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = contentColor)
        Text(text = label, color = contentColor, style = labelStyle, softWrap = false, maxLines = 1)
    }
}
