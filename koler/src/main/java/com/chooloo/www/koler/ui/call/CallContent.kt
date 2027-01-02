package com.chooloo.www.koler.ui.call

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.chooloo.www.chooloolib.ui.theme.Motion
import com.chooloo.www.chooloolib.ui.theme.Spacing
import com.chooloo.www.koler.domain.enum.CallsState

@Composable
fun CallContent(
    callerName: String,
    number: String?,
    company: String?,
    avatarName: String?,
    status: String?,
    elapsedSeconds: () -> Long?,
    isConnected: Boolean,
    isOnHold: Boolean,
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
) {
    var loadedPhotoUri by remember { mutableStateOf<String?>(null) }
    val header = @Composable { modifier: Modifier ->
        CallerHeader(
            name = callerName,
            number = number,
            company = company,
            avatarName = avatarName,
            status = status,
            phoneAccountLabel = phoneAccountLabel,
            photoUri = callerPhotoUri,
            isSpam = isSpam,
            isAvatarShown = fullScreenPhotoUri == null || loadedPhotoUri != fullScreenPhotoUri,
            elapsedSeconds = elapsedSeconds,
            isPulsing = callsState == CallsState.INCOMING || callsState == CallsState.OUTGOING,
            isCompact = isConnected,
            isDimmed = isOnHold,
            modifier = modifier.verticalScroll(rememberScrollState()),
        )
    }
    val panel = @Composable {
        CallPanel(
            callsState = callsState,
            callId = callId,
            actions = actions,
            isSwipeToAnswerEnabled = isSwipeToAnswerEnabled,
            onActionClick = onActionClick,
            onAccept = onAccept,
            onDecline = onDecline,
            onHangup = onHangup,
            modifier = Modifier.padding(bottom = Spacing.Page),
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Crossfade(targetState = fullScreenPhotoUri, animationSpec = Motion.settle()) { uri ->
            uri?.let { CallerPhotoBackground(it, onLoaded = { loadedPhotoUri = uri }) }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(Spacing.Screen),
        ) {
            if (maxWidth > maxHeight) {
                Row(modifier = Modifier.fillMaxSize()) {
                    header(Modifier.weight(1f).fillMaxHeight())
                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    ) {
                        panel()
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    header(Modifier.weight(1f).fillMaxWidth())
                    panel()
                }
            }
        }
    }
}
