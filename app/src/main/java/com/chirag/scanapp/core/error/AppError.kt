package com.chirag.scanapp.core.error

import java.io.IOException

sealed class AppError(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {

    data object Database : AppError("A database error occurred")

    data object Storage : AppError("A storage error occurred")

    data object Network : AppError("No internet connection")

    /** The AI could not answer. [reason] is safe to show to the user. */
    data class Ai(val reason: String) : AppError(reason)

    data object NotFound : AppError("The requested item was not found")

    data object ImageProcessing : AppError("The image could not be processed")

    data class Unknown(val throwable: Throwable) : AppError(
        throwable.message ?: "An unexpected error occurred",
        throwable,
    )

    companion object {
        fun from(throwable: Throwable): AppError = when (throwable) {
            is AppError -> throwable
            is IOException -> Storage
            is android.database.SQLException -> Database
            else -> Unknown(throwable)
        }
    }
}
