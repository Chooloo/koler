package com.chooloo.www.koler.ui.call

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.ui.components.list.ItemList
import com.chooloo.www.chooloolib.ui.components.list.ListItem
import com.chooloo.www.chooloolib.ui.theme.Spacing

@Composable
fun DeclineMessageSheet(
    replies: List<String>,
    message: String?,
    onReplyClick: (String) -> Unit,
    onWriteClick: () -> Unit,
    onMessageChange: (String) -> Unit,
    onSendClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shownReplies = remember { replies }

    if (message == null) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.Small)) {
            Text(
                text = stringResource(R.string.action_decline_and_send),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = Spacing.Medium),
            )
            ItemList(
                items = shownReplies,
                item = { reply -> ListItem(title = reply, onClick = { onReplyClick(reply) }) },
                modifier = Modifier.weight(1f, fill = false),
            )
            ListItem(title = stringResource(R.string.action_write_own), onClick = onWriteClick)
        }
    } else {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
        ) {
            MessageField(
                message = message,
                onMessageChange = onMessageChange,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onSendClick, enabled = message.isNotBlank()) {
                Text(stringResource(R.string.action_send))
            }
        }
    }
}

@Composable
private fun MessageField(
    message: String,
    onMessageChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    var field by remember {
        mutableStateOf(TextFieldValue(message, TextRange(message.length)))
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    OutlinedTextField(
        value = field,
        onValueChange = {
            field = it
            onMessageChange(it.text)
        },
        label = { Text(stringResource(R.string.action_decline_and_send)) },
        modifier = modifier.focusRequester(focusRequester),
    )
}
