package com.chooloo.www.chooloolib.ui.preferences

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.domain.model.ContactAccount
import com.chooloo.www.chooloolib.ui.components.list.CheckboxListItem
import com.chooloo.www.chooloolib.ui.components.list.ListItem
import com.chooloo.www.chooloolib.ui.components.list.RadioListItem

@Composable
fun ContactFilterPreferenceListItem(
    icon: ImageVector,
    title: String,
    isCustom: Boolean,
    accounts: List<ContactAccount>,
    onIsCustom: (Boolean) -> Unit,
    onIsAccountVisible: (ContactAccount, Boolean) -> Unit,
) {
    var isChoosing by remember { mutableStateOf(false) }
    val allLabel = stringResource(R.string.contact_filter_all)
    val customLabel = stringResource(R.string.contact_filter_custom)
    val deviceLabel = stringResource(R.string.contact_account_device)

    ListItem(
        title = title,
        subtitle = if (isCustom) customLabel else allLabel,
        onClick = { isChoosing = true },
        startContainer = { PreferenceIcon(icon) },
    )

    if (isChoosing) {
        AlertDialog(
            onDismissRequest = { isChoosing = false },
            title = { Text(title) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    RadioListItem(title = allLabel, isSelected = !isCustom) { onIsCustom(false) }
                    RadioListItem(title = customLabel, isSelected = isCustom) { onIsCustom(true) }
                    if (isCustom) {
                        accounts.forEach { account ->
                            CheckboxListItem(
                                title = when {
                                    account.type == null -> deviceLabel

                                    account.name == null -> account.type

                                    else -> stringResource(
                                        R.string.contact_account_label,
                                        account.name,
                                        account.type,
                                    )
                                },
                                isChecked = account.isVisible,
                                onCheckedChange = { onIsAccountVisible(account, it) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { isChoosing = false }) {
                    Text(stringResource(R.string.action_done))
                }
            },
        )
    }
}
