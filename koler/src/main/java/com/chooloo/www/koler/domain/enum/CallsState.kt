package com.chooloo.www.koler.domain.enum

enum class CallsState(val hasActions: Boolean, val isEnded: Boolean, val canManage: Boolean) {
    NO_CALLS(hasActions = false, isEnded = true, canManage = false),
    INCOMING(hasActions = false, isEnded = false, canManage = false),
    WAITING_FOR_ACCOUNT(hasActions = false, isEnded = false, canManage = false),
    OUTGOING(hasActions = true, isEnded = false, canManage = false),
    ACTIVE(hasActions = true, isEnded = false, canManage = false),
    ACTIVE_MULTI(hasActions = true, isEnded = false, canManage = true),
    CONFERENCE(hasActions = true, isEnded = false, canManage = true),
    DISCONNECTED(hasActions = false, isEnded = true, canManage = false),
}
