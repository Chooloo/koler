package com.chooloo.www.chooloolib.domain.model

class TelecomException(cause: Throwable) : Exception("Telecom request failed", cause)
