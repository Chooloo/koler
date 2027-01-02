package com.chooloo.www.koler.ui.main

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import com.chooloo.www.chooloolib.ui.common.BaseActivity
import com.chooloo.www.chooloolib.ui.contacts.ContactsViewModel
import com.chooloo.www.chooloolib.ui.dialpad.DialpadViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : BaseActivity() {
    private val mainViewModel: MainViewModel by viewModels()
    private val contactsViewModel: ContactsViewModel by viewModels()
    private val dialpadViewModel: DialpadViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        setChoolooContent {
            MainScreen(
                viewModel = mainViewModel,
                dialpadViewModel = dialpadViewModel,
                contactsViewModel = contactsViewModel,
                onDialpadRequest = ::openDialpad,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        when (intent.action) {
            ACTION_SHOW_MISSED_CALLS -> mainViewModel.onMissedCallsOpened()

            Intent.ACTION_DIAL, Intent.ACTION_VIEW ->
                intent.data?.schemeSpecificPart?.takeIf { it.isNotBlank() }?.let(::openDialpad)
        }
    }

    private fun openDialpad(number: String) {
        dialpadViewModel.setNumber(number)
        mainViewModel.onDialpadOpen()
    }

    companion object {
        const val ACTION_SHOW_MISSED_CALLS = "com.chooloo.www.koler.action.SHOW_MISSED_CALLS"
    }
}
