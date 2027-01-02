package com.chooloo.www.koler.ui.call

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.ui.common.forceLtr
import com.chooloo.www.chooloolib.ui.common.rememberExternalActions
import com.chooloo.www.chooloolib.ui.components.BottomSheet
import com.chooloo.www.chooloolib.ui.components.DialpadNumber
import com.chooloo.www.chooloolib.ui.components.Keypad
import com.chooloo.www.chooloolib.ui.components.KeypadLayout
import com.chooloo.www.chooloolib.ui.components.MessageToast
import com.chooloo.www.chooloolib.ui.components.list.ItemList
import com.chooloo.www.chooloolib.ui.components.list.ListItem
import com.chooloo.www.chooloolib.ui.components.list.RadioListItem
import com.chooloo.www.koler.domain.enum.CallState
import com.chooloo.www.koler.domain.enum.CallsState
import com.chooloo.www.koler.domain.model.CallFailure
import com.chooloo.www.koler.ui.call.CallViewModel.Sheet
import com.chooloo.www.koler.ui.common.CallLabels

@Composable
fun CallScreen(
    runWhenUnlocked: (action: () -> Unit) -> Unit,
    callViewModel: CallViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val externalActions = rememberExternalActions()
    val uiState by callViewModel.uiState.collectAsStateWithLifecycle()
    val elapsedSeconds = callViewModel.elapsedSeconds.collectAsStateWithLifecycle()
    val call = uiState.call
    val statesShownWithTime = setOf(CallState.HOLDING, CallState.DISCONNECTED)

    MessageToast(message = uiState.message, onShown = callViewModel::onMessageShown)

    BottomSheet(
        visible = uiState.sheet == Sheet.ADD_CALL,
        skipPartiallyExpanded = true,
        onDismiss = callViewModel::onSheetDismiss,
    ) {
        AddCallSheet(
            search = uiState.addCallSearch,
            runWhenUnlocked = runWhenUnlocked,
            onSearchOpen = callViewModel::onAddCallSearchOpen,
            onSearchChange = callViewModel::onAddCallSearchChange,
            onSearchClose = callViewModel::onAddCallSearchClose,
            onContactClick = callViewModel::onAddCallContactClick,
        )
    }

    BottomSheet(
        visible = uiState.sheet == Sheet.KEYPAD,
        skipPartiallyExpanded = true,
        onDismiss = callViewModel::onSheetDismiss,
    ) {
        KeypadLayout(
            number = { DialpadNumber(number = uiState.keypadValue) },
            keypad = { Keypad(onKeyClick = callViewModel::onKeypadKeyClick) },
        )
    }

    BottomSheet(
        visible = uiState.sheet == Sheet.MANAGE,
        onDismiss = callViewModel::onSheetDismiss,
    ) {
        CallsList(
            items = uiState.calls,
            onHangupCallClick = callViewModel::onHangupCall,
            onSeparateCallClick = callViewModel::onSeparateCall,
        )
    }

    BottomSheet(
        visible = uiState.sheet == Sheet.AUDIO_ROUTE,
        onDismiss = callViewModel::onSheetDismiss,
    ) {
        ItemList(
            items = uiState.audio.outputs,
            key = { it.bluetoothDevice?.id ?: it.route.name },
            item = { output ->
                RadioListItem(
                    title = output.bluetoothDevice?.name
                        ?: stringResource(CallLabels.labelRes(output.route)),
                    isSelected = output.isActive,
                ) {
                    callViewModel.onAudioOutputSelected(output)
                }
            },
        )
    }

    BottomSheet(
        visible = uiState.sheet == Sheet.DECLINE_MESSAGE,
        skipPartiallyExpanded = true,
        onDismiss = callViewModel::onSheetDismiss,
    ) {
        DeclineMessageSheet(
            replies = call?.textReplies.orEmpty(),
            message = uiState.declineMessage,
            onReplyClick = callViewModel::onDeclineMessageClick,
            onWriteClick = callViewModel::onDeclineMessageWrite,
            onMessageChange = callViewModel::onDeclineMessageChange,
            onSendClick = callViewModel::onDeclineMessageSend,
        )
    }

    BottomSheet(
        visible = uiState.callsState == CallsState.WAITING_FOR_ACCOUNT,
        onDismiss = callViewModel::onPhoneAccountDismiss,
    ) {
        ItemList(
            items = uiState.waitingCall?.phoneAccounts.orEmpty(),
            key = { it.id },
            item = { account ->
                ListItem(
                    title = account.label,
                    onClick = { callViewModel.onPhoneAccountSelected(account) },
                )
            },
        )
    }

    if (call != null || uiState.callsState != CallsState.NO_CALLS) {
        CallContent(
            callerName = call?.let { CallLabels.title(it, context) }
                ?: stringResource(R.string.caller_unknown),
            number = call?.number
                ?.takeIf { call.caller?.label != null && !call.isConference }
                ?.forceLtr(),
            company = call?.caller?.contact?.company?.takeUnless { call.isConference },
            status = call
                ?.takeUnless { it.hasStarted && it.state !in statesShownWithTime }
                ?.let { stringResource(CallLabels.labelRes(it.state)) },
            elapsedSeconds = { elapsedSeconds.value },
            isConnected = call?.hasStarted == true,
            isOnHold = call?.state == CallState.HOLDING,
            phoneAccountLabel = call?.phoneAccount?.label,
            avatarName = call?.caller?.name?.takeUnless { call.isConference },
            callerPhotoUri = call?.caller?.contact?.photoUri,
            isSpam = call?.isSpam == true,
            fullScreenPhotoUri = uiState.fullScreenPhotoUri,
            callsState = uiState.callsState,
            actions = uiState.actions,
            onActionClick = { type ->
                if (type.requiresUnlock) {
                    runWhenUnlocked { callViewModel.onCallActionClick(type) }
                } else {
                    callViewModel.onCallActionClick(type)
                }
            },
            callId = call?.id,
            isSwipeToAnswerEnabled = uiState.isSwipeToAnswerEnabled,
            onAccept = { call?.let(callViewModel::onAnswerCall) },
            onDecline = { call?.let(callViewModel::onDeclineCall) },
            onHangup = callViewModel::onHangup,
        )
    }

    uiState.failure?.let { failure ->
        CallFailureDialog(
            text = CallLabels.text(failure, context),
            onOpenSettings = if (failure == CallFailure.AirplaneMode) {
                {
                    runWhenUnlocked {
                        externalActions.openAirplaneModeSettings()
                        callViewModel.onFailureDismiss()
                    }
                }
            } else {
                null
            },
            onDismiss = callViewModel::onFailureDismiss,
        )
    }
}
