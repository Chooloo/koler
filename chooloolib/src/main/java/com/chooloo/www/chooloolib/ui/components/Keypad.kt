package com.chooloo.www.chooloolib.ui.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Voicemail
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing
import com.chooloo.www.chooloolib.ui.theme.pressScale

@Composable
fun Keypad(
    modifier: Modifier = Modifier,
    onKeyClick: (key: Char) -> Unit,
    onKeyLongClick: ((key: Char) -> Unit)? = null,
    voicemailKey: Char? = null,
) {
    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.Medium),
    ) {
        val rowCount = KeypadRow.entries.size
        val roomyKeyHeight = (maxHeight - Spacing.Medium * (rowCount - 1)) / rowCount
        val rowGap = if (roomyKeyHeight < Sizes.KeypadKeyMin) Spacing.Small else Spacing.Medium
        val keyHeight = (maxHeight - rowGap * (rowCount - 1)) / rowCount
        val keyWidth = (maxWidth - Spacing.Large * 2) / 3
        val keySize = minOf(keyWidth, keyHeight, Sizes.KeypadKey).coerceAtLeast(0.dp)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(verticalArrangement = Arrangement.spacedBy(rowGap)) {
                KeypadRow.entries.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Large)) {
                        row.keys.forEach { key ->
                            val isVoicemail = key == voicemailKey
                            val hasHintIcon = isVoicemail && keySize >= Sizes.KeypadHintKeyMin
                            KeypadKey(
                                key = key,
                                size = keySize,
                                hintIcon = if (hasHintIcon) Icons.Rounded.Voicemail else null,
                                onClick = { onKeyClick(key) },
                                onLongClick = onKeyLongClick?.let { { it(key) } },
                                onLongClickLabel =
                                    if (isVoicemail) stringResource(R.string.voicemail) else null,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeypadKey(
    key: Char,
    size: Dp,
    hintIcon: ImageVector?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onLongClickLabel: String?,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .pressScale(interactionSource)
            .size(size),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = onLongClickLabel,
                interactionSource = interactionSource,
            ),
        ) {
            Text(text = key.toString(), style = MaterialTheme.typography.headlineLarge)
            if (hintIcon != null) {
                Icon(
                    imageVector = hintIcon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = Spacing.ExtraSmall)
                        .size(Sizes.KeypadHintIcon),
                )
            }
        }
    }
}
