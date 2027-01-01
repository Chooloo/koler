package com.chooloo.www.koler.ui.call

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage

@Composable
fun CallerPhotoBackground(photoUri: String, onLoaded: () -> Unit) {
    val background = MaterialTheme.colorScheme.background
    AsyncImage(
        model = photoUri,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        onSuccess = { onLoaded() },
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val fadeAlpha = 0.75f
                val bottomFadeAlpha = 0.2f
                val fadeStart = 0.4f
                val fade = background.copy(alpha = fadeAlpha)
                val bottomFade = background.copy(alpha = bottomFadeAlpha)
                val brush = if (size.width > size.height) {
                    SolidColor(fade)
                } else {
                    Brush.verticalGradient(fadeStart to fade, 1f to bottomFade)
                }
                onDrawWithContent {
                    drawContent()
                    drawRect(brush)
                }
            },
    )
}
