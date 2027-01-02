package com.chooloo.www.koler.ui.call

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.util.lerp
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.ui.components.Avatar
import com.chooloo.www.chooloolib.ui.components.Reveal
import com.chooloo.www.chooloolib.ui.theme.Motion
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing
import kotlin.math.roundToInt

@Composable
fun CallerHeader(
    name: String,
    number: String?,
    company: String?,
    avatarName: String?,
    status: String?,
    phoneAccountLabel: String?,
    photoUri: String?,
    isSpam: Boolean,
    isAvatarShown: Boolean,
    elapsedSeconds: () -> Long?,
    isPulsing: Boolean,
    isCompact: Boolean,
    isDimmed: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Small, Alignment.CenterVertically),
        modifier = modifier,
    ) {
        CallerPicture(
            name = avatarName,
            photoUri = photoUri,
            isShown = isAvatarShown,
            isPulsing = isPulsing,
            isCompact = isCompact,
            isDimmed = isDimmed,
        )
        Text(
            text = name,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Spacing.Medium),
        )
        number?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        company?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isSpam) {
            Text(
                text = stringResource(R.string.label_spam),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        CallStatus(status = status, elapsedSeconds = elapsedSeconds)
        phoneAccountLabel?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CallStatus(status: String?, elapsedSeconds: () -> Long?) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(
            Spacing.Small,
            Alignment.CenterHorizontally,
        ),
    ) {
        status?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        elapsedSeconds()?.let { RollingTime(seconds = it) }
    }
}

@Composable
private fun CallerPicture(
    name: String?,
    photoUri: String?,
    isShown: Boolean,
    isPulsing: Boolean,
    isCompact: Boolean,
    isDimmed: Boolean,
) {
    val compactScale = 0.8f
    val dimmedAlpha = 0.5f
    val scale = animateFloatAsState(
        targetValue = when {
            !isShown -> 0f
            isCompact -> compactScale
            else -> 1f
        },
        animationSpec = Motion.Grow,
        label = "pictureScale",
    )
    val alpha = animateFloatAsState(
        targetValue = if (isDimmed) dimmedAlpha else 1f,
        animationSpec = Motion.settle(),
        label = "pictureAlpha",
    )
    Box(
        modifier = Modifier.layout { measurable, _ ->
            val picture = measurable.measure(Constraints())
            val shownScale = scale.value.coerceAtLeast(0f)
            val size = (picture.width * shownScale).roundToInt()
            layout(size, size) {
                val offset = (size - picture.width) / 2
                picture.placeWithLayer(offset, offset) {
                    scaleX = shownScale
                    scaleY = shownScale
                    this.alpha = alpha.value
                }
            }
        },
    ) {
        Reveal(
            visible = isPulsing && isShown,
            hiddenScale = 1f,
            modifier = Modifier.matchParentSize(),
        ) {
            PulseRings()
        }
        Avatar(name = name, photoUri = photoUri, size = Sizes.AvatarCall)
    }
}

@Composable
private fun PulseRings() {
    val ringCount = 2
    val pulseMillis = 2000
    val maxScale = 1.4f
    val startAlpha = 0.35f
    val color = MaterialTheme.colorScheme.primary
    val transition = rememberInfiniteTransition(label = "pulse")
    val rings = List(ringCount) { index ->
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(pulseMillis, easing = LinearOutSlowInEasing),
                initialStartOffset = StartOffset(index * pulseMillis / ringCount),
            ),
            label = "ring",
        )
    }
    Spacer(
        modifier = Modifier.fillMaxSize().drawBehind {
            rings.forEach { ring ->
                drawCircle(
                    color = color,
                    radius = size.minDimension / 2 * lerp(1f, maxScale, ring.value),
                    alpha = (1f - ring.value) * startAlpha,
                )
            }
        },
    )
}
