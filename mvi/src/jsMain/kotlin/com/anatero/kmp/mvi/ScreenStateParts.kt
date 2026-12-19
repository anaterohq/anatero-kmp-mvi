@file:OptIn(ExperimentalJsExport::class)

package com.anatero.kmp.mvi

/**
 * A [ScreenState] as TypeScript reads it: [status] is `loading`, `content`, `error` or `offline`; [data] the content,
 * null otherwise; [reason] the [ErrorReason] name when it failed. Read with [screenStateOf].
 */
@JsExport
public class ScreenStateParts(
    public val status: String,
    public val data: Any?,
    /** Content that loads again. */
    public val refreshing: Boolean,
    /** A reload failed over content that stays on screen. */
    public val refreshFailed: Boolean,
    public val reason: String?,
    /** Offline, and trying again. */
    public val retrying: Boolean,
)

/** [state], a [ScreenState] of any content, in parts; anything else reads as loading. */
@JsExport
public fun screenStateOf(state: Any?): ScreenStateParts = when (state) {
    is ScreenState.Content<*> -> ScreenStateParts(
        status = "content",
        data = state.data,
        refreshing = state.refreshing,
        refreshFailed = state.failure != null,
        reason = (state.failure as? ScreenState.Error)?.reason?.name,
        retrying = false,
    )
    is ScreenState.Error -> ScreenStateParts("error", null, false, false, state.reason.name, false)
    is ScreenState.Offline -> ScreenStateParts("offline", null, false, false, null, state.retrying)
    else -> ScreenStateParts("loading", null, false, false, null, false)
}

/**
 * A [ScreenState] from its parts, the reverse of [screenStateOf], so a story hands a screen a state as its ViewModel
 * would. [status] is `content`, `error`, `offline` or `loading`; [reason] is an [ErrorReason] name.
 */
@JsExport
public fun screenStateFrom(status: String, data: Any?, refreshing: Boolean, refreshFailed: Boolean, reason: String?, retrying: Boolean): Any {
    val error = reason?.let { ScreenState.Error(ErrorReason.valueOf(it)) }
    return when (status) {
        "content" -> ScreenState.Content(data, refreshing, if (refreshFailed) error ?: ScreenState.Offline(retrying) else null)
        "error" -> error ?: ScreenState.Error(ErrorReason.Unknown)
        "offline" -> ScreenState.Offline(retrying)
        else -> ScreenState.Loading
    }
}
