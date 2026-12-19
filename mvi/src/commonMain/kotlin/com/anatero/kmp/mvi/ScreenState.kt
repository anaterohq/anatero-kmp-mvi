package com.anatero.kmp.mvi

import com.anatero.kmp.connectivity.OfflineException
import kotlinx.coroutines.CancellationException

/**
 * The four states of a screen, or a part of one, that loads data. The ViewModel
 * sets it from `load()`; the screen draws it with one exhaustive `when`. Starts as [Loading].
 */
public sealed class ScreenState<out T> {
    /** Nothing to show yet. */
    public data object Loading : ScreenState<Nothing>()

    /**
     * The data. [refreshing] is true while it loads again; [failure] is why the last reload failed, shown as a
     * banner over the data that stays on screen.
     */
    public data class Content<T>(val data: T, val refreshing: Boolean = false, val failure: Failure? = null) : ScreenState<T>()

    /** Why the screen couldn't load, or reload. */
    public sealed class Failure : ScreenState<Nothing>()

    /** The server answered with an error. Retrying won't help with [ErrorReason.NotFound] or [ErrorReason.NotAllowed]. */
    public data class Error(val reason: ErrorReason) : Failure()

    /**
     * The request didn't reach the server. The screen reloads by itself once the device is back online, and
     * [retrying] is true while it tries again, so the Retry button can show progress.
     */
    public data class Offline(val retrying: Boolean = false) : Failure()
}

/** Why a load failed, for a sentence the user can read. Never show an exception's message instead. */
public enum class ErrorReason { NotFound, NotAllowed, Server, Unknown }

/** A failure the API client has already given an [ErrorReason]. */
public open class ReasonException(public val reason: ErrorReason, message: String? = null, cause: Throwable? = null) : Exception(message, cause)

/** The data, when there is some on screen. */
public val <T> ScreenState<T>.dataOrNull: T? get() = (this as? ScreenState.Content<T>)?.data

/** Loading again: content stays and shows it's refreshing, offline shows its Retry button busy, anything else is [ScreenState.Loading]. */
public fun <T> ScreenState<T>.loadingAgain(): ScreenState<T> = when (this) {
    is ScreenState.Content -> copy(refreshing = true)
    is ScreenState.Offline -> copy(retrying = true)
    else -> ScreenState.Loading
}

/**
 * The state after [e]: a banner over content that's already on screen, otherwise offline or an error. Logs [e]
 * with its stack trace.
 */
public fun <T> ScreenState<T>.failed(e: Throwable): ScreenState<T> {
    if (e is CancellationException) throw e
    val failure = e.toFailure()
    if (failure !is ScreenState.Offline) e.printStackTrace()
    return if (this is ScreenState.Content) copy(refreshing = false, failure = failure) else failure
}

/** Offline for an [OfflineException], otherwise an error with the exception's [ErrorReason]. */
public fun Throwable.toFailure(): ScreenState.Failure = when (this) {
    is OfflineException -> ScreenState.Offline()
    is ReasonException -> ScreenState.Error(reason)
    else -> ScreenState.Error(ErrorReason.Unknown)
}
