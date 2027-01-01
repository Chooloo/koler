package com.chooloo.www.chooloolib.ui.dialpad

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.zIndex
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.ui.components.FloatingBubble
import com.chooloo.www.chooloolib.ui.components.Keypad
import com.chooloo.www.chooloolib.ui.components.KeypadLayout
import com.chooloo.www.chooloolib.ui.components.Reveal
import com.chooloo.www.chooloolib.ui.contacts.ContactListItem
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing

@Composable
fun Dialpad(
    modifier: Modifier = Modifier,
    input: DialpadInput,
    isHiddenCallOffered: Boolean,
    suggestions: List<Contact>,
    onSuggestionClick: (Contact) -> Unit,
    onInputChange: (DialpadInput) -> Unit,
    onCallClick: () -> Unit,
    onCallHiddenClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onDeleteLongClick: () -> Unit,
    onAddContactClick: () -> Unit,
    onKeyClick: (key: Char) -> Unit,
    onKeyLongClick: ((key: Char) -> Unit)?,
) {
    KeypadLayout(
        modifier = modifier.fillMaxSize(),
        suggestions = {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(suggestions, key = { "${it.id}_${it.number}" }) { contact ->
                    ContactListItem(
                        contact = contact,
                        onClick = { onSuggestionClick(contact) },
                        menuItems = emptyList(),
                    )
                }
            }
        },
        number = {
            DialpadField(input = input, onInputChange = onInputChange)
        },
        keypad = {
            Keypad(
                onKeyClick = onKeyClick,
                onKeyLongClick = onKeyLongClick,
                voicemailKey = DialpadViewModel.VOICEMAIL_KEY,
            )
        },
        actions = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Spacing.Medium),
            ) {
                val sideOffset = Sizes.Button / 2 + Spacing.Medium + Sizes.ButtonLarge / 2
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
                ) {
                    Reveal(
                        visible = input.text.isNotEmpty(),
                        hiddenOffsetX = sideOffset,
                        hiddenScale = 1f,
                    ) {
                        FloatingBubble(
                            icon = Icons.Rounded.PersonAdd,
                            contentDescription = stringResource(R.string.cd_add_contact),
                            onClick = onAddContactClick,
                            size = Sizes.Button,
                        )
                    }
                    CallBubble(
                        isHiddenCallOffered = isHiddenCallOffered,
                        onCallClick = onCallClick,
                        onCallHiddenClick = onCallHiddenClick,
                        modifier = Modifier.zIndex(1f),
                    )
                    Reveal(
                        visible = input.text.isNotEmpty(),
                        hiddenOffsetX = -sideOffset,
                        hiddenScale = 1f,
                    ) {
                        FloatingBubble(
                            icon = Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = stringResource(R.string.cd_backspace),
                            onClick = onDeleteClick,
                            onLongClick = onDeleteLongClick,
                            size = Sizes.Button,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun CallBubble(
    isHiddenCallOffered: Boolean,
    onCallClick: () -> Unit,
    onCallHiddenClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isMenuOpen by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier) {
        FloatingBubble(
            icon = Icons.Rounded.Call,
            contentDescription = stringResource(R.string.cd_call),
            onClick = onCallClick,
            onLongClick = if (isHiddenCallOffered) ({ isMenuOpen = true }) else null,
            size = Sizes.ButtonLarge,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        )
        DropdownMenu(
            expanded = isMenuOpen,
            onDismissRequest = { isMenuOpen = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_call_number_hidden)) },
                onClick = {
                    isMenuOpen = false
                    onCallHiddenClick()
                },
            )
        }
    }
}
