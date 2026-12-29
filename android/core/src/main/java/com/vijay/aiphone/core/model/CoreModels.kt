package com.vijay.aiphone.core.model

enum class AppLanguage(
    val code: String,
    val displayName: String,
    val nativeLabel: String,
    val speechLocaleTag: String,
) {
    ENGLISH("en", "English", "English", "en-IN"),
    HINGLISH("hi-en", "Hinglish", "Hinglish", "en-IN"),
    HINDI("hi", "Hindi", "हिन्दी", "hi-IN"),
}

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Failure(
        val error: AppError,
    ) : AppResult<Nothing>
}

sealed interface AppError {
    val message: String

    data class PermissionDenied(
        val permissionName: String,
        override val message: String,
    ) : AppError

    data class UnsupportedAction(
        val action: String,
        override val message: String,
    ) : AppError

    data class ValidationFailed(
        override val message: String,
    ) : AppError

    data class Network(
        override val message: String,
        val isOffline: Boolean = false,
    ) : AppError

    data class RateLimited(
        val retryAfterMs: Long,
        override val message: String,
    ) : AppError

    data class Cancelled(
        override val message: String = "Operation cancelled by user",
    ) : AppError

    data class PlatformFailure(
        override val message: String,
        val causeClass: String? = null,
    ) : AppError
}
