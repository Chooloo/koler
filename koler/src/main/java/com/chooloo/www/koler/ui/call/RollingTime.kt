package com.chooloo.www.koler.ui.call

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.LayoutDirection
import com.chooloo.www.chooloolib.ui.theme.Motion

@Composable
fun RollingTime(seconds: Long, modifier: Modifier = Modifier) {
    val time = DateUtils.formatElapsedTime(seconds)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier = modifier.clearAndSetSemantics { text = AnnotatedString(time) }) {
            time.forEachIndexed { index, character ->
                key(time.length - index) { RollingCharacter(character) }
            }
        }
    }
}

@Composable
private fun RollingCharacter(character: Char) {
    AnimatedContent(
        targetState = character,
        transitionSpec = {
            fadeIn(Motion.settle()) + slideInVertically(Motion.settle()) { it / 2 } togetherWith
                fadeOut(Motion.settle()) + slideOutVertically(Motion.settle()) { -it / 2 } using
                SizeTransform(clip = false)
        },
        label = "rollingCharacter",
    ) { shownCharacter ->
        Text(
            text = shownCharacter.toString(),
            style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
