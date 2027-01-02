package com.chooloo.www.chooloolib.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.util.lerp
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.ui.theme.Motion
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing
import com.chooloo.www.chooloolib.ui.theme.pressScale
import com.chooloo.www.chooloolib.ui.theme.softShadow

private const val OPENNESS_VISIBILITY_THRESHOLD = 0.001f

@Composable
fun FloatingSearchField(
    isOpen: Boolean,
    text: String,
    @StringRes hintRes: Int,
    onOpen: () -> Unit,
    onTextChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val openness = animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        animationSpec = Motion.settle(),
        visibilityThreshold = OPENNESS_VISIBILITY_THRESHOLD,
        label = "searchOpenness",
    )

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val inputWidth = maxWidth - Sizes.Bar
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .layout { measurable, constraints ->
                    val width = lerp(Sizes.Bar.roundToPx(), constraints.maxWidth, openness.value)
                    val placeable =
                        measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                }
                .pressScale(
                    interactionSource,
                    if (isOpen) Motion.PRESSED_ROW_SCALE else Motion.PRESSED_SCALE,
                )
                .softShadow()
                .height(Sizes.Bar),
        ) {
            Row {
                SearchToggle(
                    isOpen = isOpen,
                    interactionSource = interactionSource,
                    onClick = if (isOpen) onClose else onOpen,
                )
                if (isOpen) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clipToBounds(),
                    ) {
                        SearchInput(
                            text = text,
                            hintRes = hintRes,
                            onTextChange = onTextChange,
                            modifier = Modifier
                                .wrapContentWidth(Alignment.End, unbounded = true)
                                .width(inputWidth),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchToggle(
    isOpen: Boolean,
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit,
) {
    val label = stringResource(if (isOpen) R.string.cd_close_search else R.string.cd_search)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(Sizes.Bar)
            .clip(CircleShape)
            .clickable(role = Role.Button, interactionSource = interactionSource, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        Crossfade(
            targetState = isOpen,
            animationSpec = Motion.settle(),
            label = "searchIcon",
        ) { isCloseShown ->
            Icon(
                imageVector = if (isCloseShown) Icons.Rounded.Close else Icons.Rounded.Search,
                contentDescription = null,
            )
        }
    }
}

@Composable
private fun SearchInput(
    text: String,
    @StringRes hintRes: Int,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val textStyle =
        MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    BasicTextField(
        value = text,
        onValueChange = onTextChange,
        singleLine = true,
        textStyle = textStyle,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
        modifier = modifier
            .fillMaxHeight()
            .focusRequester(focusRequester),
        decorationBox = { innerTextField ->
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.padding(end = Spacing.Large),
            ) {
                if (text.isEmpty()) {
                    Text(
                        text = stringResource(hintRes),
                        style = textStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                innerTextField()
            }
        },
    )
}
