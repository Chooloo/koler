package com.chooloo.www.koler.ui.call

import android.app.Activity
import android.app.KeyguardManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.ui.components.FloatingBottomBar
import com.chooloo.www.chooloolib.ui.contacts.ContactsScreen
import com.chooloo.www.chooloolib.ui.dialpad.DialpadScreen

@Composable
fun AddCallSheet(
    search: String?,
    onSearchOpen: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSearchClose: () -> Unit,
    onContactClick: (Contact) -> Unit,
    onClose: () -> Unit,
) {
    val activity = checkNotNull(LocalActivity.current) { "AddCallSheet needs an activity" }
    // The call screen shows over the lock screen, so contacts must not stay browsable there.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (!activity.isChangingConfigurations) {
            onSearchClose()
            onClose()
        }
    }

    CompositionLocalProvider(LocalViewModelStoreOwner provides rememberViewModelStoreOwner()) {
        Column {
            FloatingBottomBar(
                isSearching = search != null,
                searchText = search.orEmpty(),
                searchHintRes = R.string.hint_search_contacts,
                onSearchOpen = { runUnlocked(activity, onSearchOpen) },
                onSearchTextChange = onSearchChange,
                onSearchClose = onSearchClose,
                content = {},
            )
            if (search == null) {
                DialpadScreen()
            } else {
                ContactsScreen(filter = search, withFavorites = false, onItemClick = onContactClick)
            }
        }
    }
}

private fun runUnlocked(activity: Activity, action: () -> Unit) {
    val keyguardManager = activity.getSystemService(KeyguardManager::class.java)
    if (!keyguardManager.isKeyguardLocked) {
        action()
        return
    }
    keyguardManager.requestDismissKeyguard(
        activity,
        object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() = action()
        },
    )
}
