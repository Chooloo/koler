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
import com.chooloo.www.chooloolib.ui.theme.Layout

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
                val fade = background.copy(alpha = Layout.CALLER_PHOTO_FADE)
                val brush = if (size.width > size.height) {
                    SolidColor(fade)
                } else {
                    Brush.verticalGradient(
                        Layout.CALLER_PHOTO_FADE_START to fade,
                        1f to background.copy(alpha = Layout.CALLER_PHOTO_FADE_BOTTOM),
                    )
                }
                onDrawWithContent {
                    drawContent()
                    drawRect(brush)
                }
            },
    )
}
