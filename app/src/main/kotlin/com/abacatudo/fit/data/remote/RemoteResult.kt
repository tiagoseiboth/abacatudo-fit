package com.abacatudo.fit.data.remote

enum class RemoteErrorKind {
    OFFLINE,
    TIMEOUT,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    NETWORK_ERROR,
    PARSE_ERROR,
    INVALID_IMAGE,
    IMAGE_TOO_LARGE,
    SERVER_ERROR,
}

sealed interface RemoteResult<out T> {
    data class Success<T>(val data: T) : RemoteResult<T>
    data class Error(val kind: RemoteErrorKind, val messagePtBr: String) : RemoteResult<Nothing>
}
