package com.chooloo.www.chooloolib.domain.model

data class PhoneLookup(
    val contactId: Long,
    val name: String?,
    val label: String? = null,
    val type: Int = 0,
    val photoUri: String? = null,
    val largePhotoUri: String? = null,
    val company: String? = null,
)
