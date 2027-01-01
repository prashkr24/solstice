package app.solstice.jellyfin.core.model

import kotlinx.serialization.Serializable

/**
 * Unified result wrapper for asynchronous repository and network operations across Solstice.
 */
sealed interface AppResult<out T> {
    data class Success<out T>(val data: T) : AppResult<T>

    data class Error(
        val message: String,
        val cause: Throwable? = null,
        val errorCode: Int? = null,
        val isNetworkError: Boolean = false,
    ) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> =
    when (this) {
        is AppResult.Success -> AppResult.Success(transform(data))
        is AppResult.Error -> this
    }

inline fun <T, R> AppResult<T>.flatMap(transform: (T) -> AppResult<R>): AppResult<R> =
    when (this) {
        is AppResult.Success -> transform(data)
        is AppResult.Error -> this
    }

fun <T> AppResult<T>.getOrNull(): T? =
    when (this) {
        is AppResult.Success -> data
        is AppResult.Error -> null
    }

fun <T> AppResult<T>.getOrDefault(defaultValue: T): T =
    when (this) {
        is AppResult.Success -> data
        is AppResult.Error -> defaultValue
    }

inline fun <T> AppResult<T>.onSuccess(action: (T) -> Unit): AppResult<T> {
    if (this is AppResult.Success) action(data)
    return this
}

inline fun <T> AppResult<T>.onError(action: (AppResult.Error) -> Unit): AppResult<T> {
    if (this is AppResult.Error) action(this)
    return this
}

inline fun <T> runAppCatching(
    defaultErrorMessage: String = "Unexpected error",
    block: () -> T,
): AppResult<T> =
    try {
        AppResult.Success(block())
    } catch (t: Throwable) {
        AppResult.Error(
            message = t.message?.takeIf { it.isNotBlank() } ?: defaultErrorMessage,
            cause = t,
        )
    }

/**
 * Standard paged collection payload used across library, search, and discover endpoints.
 */
@Serializable
data class PagedResult<T>(
    val items: List<T>,
    val totalCount: Int,
    val startIndex: Int = 0,
) {
    val hasMore: Boolean
        get() = startIndex + items.size < totalCount
}
