package com.chooloo.www.chooloolib.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.offset
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing

@Composable
fun KeypadLayout(
    number: @Composable () -> Unit,
    keypad: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    suggestions: @Composable () -> Unit = {},
    actions: @Composable () -> Unit = {},
) {
    Layout(
        contents = listOf(suggestions, number, keypad, actions),
        modifier = modifier,
    ) { (suggestionsSlot, numberSlot, keypadSlot, actionsSlot), constraints ->
        val suggestionsMeasurable = suggestionsSlot.firstOrNull()
        val numberMeasurable = numberSlot.first()
        val actionsMeasurable = actionsSlot.firstOrNull()
        val width = constraints.maxWidth
        val gap = Spacing.Large.roundToPx()
        val keypadMinHeight =
            (Sizes.KeypadKeyMin + Spacing.Medium) * KeypadRow.entries.size + Spacing.Medium
        val isSideBySide = constraints.hasBoundedHeight &&
            width >= Sizes.KeypadPaneMin.roundToPx() * 2 + gap &&
            constraints.maxHeight - numberMeasurable.maxIntrinsicHeight(width) -
            (actionsMeasurable?.maxIntrinsicHeight(width) ?: 0) < keypadMinHeight.roundToPx()

        val paneWidth = if (isSideBySide) (width - gap) / 2 else width
        val paneConstraints = Constraints(maxWidth = paneWidth, maxHeight = constraints.maxHeight)
        val numberPlaceable = numberMeasurable.measure(paneConstraints)
        val actionsPlaceable = actionsMeasurable?.measure(paneConstraints)
        val detailsHeight = numberPlaceable.height + (actionsPlaceable?.height ?: 0)
        val keypadOffset = if (isSideBySide) 0 else -detailsHeight
        val keypadPlaceable =
            keypadSlot.first().measure(paneConstraints.offset(vertical = keypadOffset))

        val stackHeight =
            if (isSideBySide) detailsHeight else detailsHeight + keypadPlaceable.height
        val height = constraints.constrainHeight(maxOf(stackHeight, keypadPlaceable.height))
        val spareHeight = (height - stackHeight).coerceAtLeast(0)
        val suggestionsPlaceable =
            suggestionsMeasurable?.measure(Constraints.fixed(paneWidth, spareHeight))

        val isCentered = isSideBySide && suggestionsPlaceable == null
        val numberTop = if (isCentered) spareHeight / 2 else spareHeight
        val numberBottom = numberTop + numberPlaceable.height
        val keypadTop = if (isSideBySide) (height - keypadPlaceable.height) / 2 else numberBottom
        val actionsTop = if (isSideBySide) numberBottom else keypadTop + keypadPlaceable.height
        layout(width, height) {
            suggestionsPlaceable?.placeRelative(0, 0)
            numberPlaceable.placeRelative(0, numberTop)
            keypadPlaceable.placeRelative(width - paneWidth, keypadTop)
            actionsPlaceable?.placeRelative(0, actionsTop)
        }
    }
}
