package com.chooloo.www.koler.ui.call

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.PeopleAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.ui.components.FloatingBubble
import com.chooloo.www.chooloolib.ui.theme.Colors
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing
import com.chooloo.www.koler.domain.enum.CallsState

@Composable
fun CallControls(
    callsState: CallsState,
    callId: String?,
    isSwipeToAnswerEnabled: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onHangup: () -> Unit,
    onManage: () -> Unit,
) {
    if (callsState == CallsState.INCOMING) {
        if (isSwipeToAnswerEnabled) {
            key(callId) { SwipeToAnswer(onAccept = onAccept, onDecline = onDecline) }
        } else {
            IncomingControls(onAccept = onAccept, onDecline = onDecline)
        }
    } else {
        OngoingControls(
            canManage = callsState.canManage,
            onHangup = onHangup,
            onManage = onManage,
        )
    }
}

@Composable
private fun IncomingControls(onAccept: () -> Unit, onDecline: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.SpaceAround,
        modifier = Modifier.fillMaxWidth(),
    ) {
        HangupBubble(onClick = onDecline)
        FloatingBubble(
            icon = Icons.Rounded.Call,
            contentDescription = stringResource(R.string.cd_accept_call),
            onClick = onAccept,
            size = Sizes.ButtonLarge,
            containerColor = Colors.CallAccept,
            contentColor = Colors.OnCall,
        )
    }
}

@Composable
private fun OngoingControls(canManage: Boolean, onHangup: () -> Unit, onManage: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraLarge),
    ) {
        HangupBubble(onClick = onHangup)
        if (canManage) {
            FloatingBubble(
                icon = Icons.Rounded.PeopleAlt,
                contentDescription = stringResource(R.string.cd_manage_call),
                onClick = onManage,
                size = Sizes.Button,
            )
        }
    }
}

@Composable
private fun HangupBubble(onClick: () -> Unit) {
    FloatingBubble(
        icon = Icons.Rounded.CallEnd,
        contentDescription = stringResource(R.string.cd_hangup_call),
        onClick = onClick,
        size = Sizes.ButtonLarge,
        containerColor = Colors.CallDecline,
        contentColor = Colors.OnCall,
    )
}
