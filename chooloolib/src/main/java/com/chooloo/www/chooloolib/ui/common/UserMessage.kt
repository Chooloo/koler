package com.chooloo.www.chooloolib.ui.common

import androidx.annotation.StringRes
import com.chooloo.www.chooloolib.R

enum class UserMessage(@StringRes val textRes: Int) {
    CALL_FAILED(R.string.error_call_failed),
    CONTACT_DELETION_FAILED(R.string.error_contact_deletion_failed),
    CONTACT_FAVORITE_CHANGE_FAILED(R.string.error_contact_favorite_change_failed),
    CONTACT_BLOCK_CHANGE_FAILED(R.string.error_contact_block_change_failed),
    CLEAR_RECENTS_FAILED(R.string.error_clear_recents_failed),
    DELETE_RECENTS_FAILED(R.string.error_delete_recents_failed),
    NUMBER_LABEL_CHANGE_FAILED(R.string.error_number_label_change_failed),
    CONTACT_ACCOUNT_VISIBILITY_FAILED(R.string.error_contact_account_visibility_failed),
    SPAM_CHANGE_FAILED(R.string.error_spam_change_failed),
    SWIPE_ACTION_NOT_SET(R.string.explain_set_swipe_actions),
}
