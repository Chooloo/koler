package com.chooloo.www.koler.ui.call

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.ui.components.Avatar
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing
import com.chooloo.www.koler.domain.enum.CallsState

@Composable
fun CallContent(
    callerName: String,
    number: String?,
    company: String?,
    avatarName: String?,
    status: String?,
    phoneAccountLabel: String?,
    callerPhotoUri: String?,
    isSpam: Boolean,
    fullScreenPhotoUri: String?,
    callsState: CallsState,
    actions: List<CallAction>,
    onActionClick: (CallActionType) -> Unit,
    callId: String?,
    isSwipeToAnswerEnabled: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onHangup: () -> Unit,
    onManage: () -> Unit,
) {
    var isPhotoLoaded by remember(fullScreenPhotoUri) { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        fullScreenPhotoUri?.let { CallerPhotoBackground(it, onLoaded = { isPhotoLoaded = true }) }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(Spacing.Screen),
        ) {
            val header = @Composable {
                CallerHeader(
                    callerName,
                    number,
                    company,
                    avatarName,
                    status,
                    phoneAccountLabel,
                    callerPhotoUri,
                    isSpam,
                    isAvatarShown = !isPhotoLoaded,
                )
            }
            val buttons = @Composable {
                if (callsState.hasActions) {
                    CallActions(actions = actions, onActionClick = onActionClick)
                }
                if (!callsState.isEnded) {
                    CallControls(
                        callsState,
                        callId,
                        isSwipeToAnswerEnabled,
                        onAccept,
                        onDecline,
                        onHangup,
                        onManage,
                    )
                }
            }

            val height = maxHeight
            if (maxWidth > height) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
                        header()
                    }
                    ScrollingColumn(minHeight = height, modifier = Modifier.weight(1f)) {
                        buttons()
                    }
                }
            } else {
                ScrollingColumn(minHeight = height, modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.padding(top = Spacing.ExtraLarge)) { header() }
                    buttons()
                }
            }
        }
    }
}

@Composable
private fun ScrollingColumn(minHeight: Dp, modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .heightIn(min = minHeight)
            .padding(vertical = Spacing.ExtraLarge),
    ) {
        content()
    }
}

@Composable
private fun CallerHeader(
    name: String,
    number: String?,
    company: String?,
    avatarName: String?,
    status: String?,
    phoneAccountLabel: String?,
    photoUri: String?,
    isSpam: Boolean,
    isAvatarShown: Boolean,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Small),
    ) {
        if (isAvatarShown) {
            Avatar(name = avatarName, photoUri = photoUri, size = Sizes.AvatarLarge)
        }
        Text(
            text = name,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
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
        status?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        phoneAccountLabel?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

fun callStatus(elapsedSeconds: Long?, stateLabel: String?): String? =
    elapsedSeconds?.let(DateUtils::formatElapsedTime) ?: stateLabel
