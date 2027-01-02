package com.chooloo.www.chooloolib.domain.model

sealed class ContentException(val uri: String) : Exception() {
    override val message: String get() = "${javaClass.simpleName}(uri=$uri)"

    class ProviderUnavailable(uri: String) : ContentException(uri)

    class InsertFailed(uri: String) : ContentException(uri)

    class RequestFailed(uri: String, override val cause: Throwable) : ContentException(uri)

    class NoMatchingRow(uri: String) : ContentException(uri)

    class RowNotChanged(uri: String, val id: Long) : ContentException(uri) {
        override val message: String get() = "${javaClass.simpleName}(uri=$uri, id=$id)"
    }
}
