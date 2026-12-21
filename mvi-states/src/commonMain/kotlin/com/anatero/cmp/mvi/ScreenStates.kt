package com.anatero.cmp.mvi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.anatero.cmp.mvi.states.resources.Res
import com.anatero.cmp.mvi.states.resources.state_error_not_allowed_body
import com.anatero.cmp.mvi.states.resources.state_error_not_allowed_title
import com.anatero.cmp.mvi.states.resources.state_error_not_found_body
import com.anatero.cmp.mvi.states.resources.state_error_not_found_title
import com.anatero.cmp.mvi.states.resources.state_error_server_body
import com.anatero.cmp.mvi.states.resources.state_error_server_title
import com.anatero.cmp.mvi.states.resources.state_error_unknown_body
import com.anatero.cmp.mvi.states.resources.state_error_unknown_title
import com.anatero.cmp.mvi.states.resources.state_go_back
import com.anatero.cmp.mvi.states.resources.state_loading
import com.anatero.cmp.mvi.states.resources.state_offline_body
import com.anatero.cmp.mvi.states.resources.state_offline_title
import com.anatero.cmp.mvi.states.resources.state_refresh_failed
import com.anatero.cmp.mvi.states.resources.state_refresh_offline
import com.anatero.cmp.mvi.states.resources.state_retry
import com.anatero.cmp.automationcontext.automationButton
import com.anatero.cmp.automationcontext.automationContext
import com.anatero.cmp.automationcontext.automationId
import com.anatero.cmp.automationcontext.automationText
import com.anatero.kmp.mvi.ErrorReason
import com.anatero.kmp.mvi.ScreenState
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Draws a [ScreenState]: [LoadingState], [ErrorState], [OfflineState], or [content] with the data. Content that
 * failed to reload keeps showing, under a [RefreshFailedBanner]. [onLeave] is the way out for an error that
 * retrying won't fix, usually the screen's Back.
 */
@Composable
public fun <T> ScreenStateContent(
    state: ScreenState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onLeave: (() -> Unit)? = null,
    content: @Composable (T) -> Unit,
) {
    when (state) {
        ScreenState.Loading -> LoadingState(modifier)
        is ScreenState.Content -> Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RefreshFailedBanner(state.failure, state.refreshing, onRetry)
            Box(Modifier.weight(1f, fill = false)) { content(state.data) }
        }
        is ScreenState.Error -> ErrorState(state.reason, onRetry, modifier, onLeave)
        is ScreenState.Offline -> OfflineState(state.retrying, onRetry, modifier)
    }
}

/**
 * What [LoadingState] draws while a screen loads. The default is a progress indicator that waits 300 ms, so a fast
 * load doesn't flash. Provide your own (an app's branded loader, say) to change it everywhere.
 */
public val LocalLoadingIndicator: ProvidableCompositionLocal<@Composable () -> Unit> = staticCompositionLocalOf { { DefaultLoadingIndicator() } }

/**
 * The loading state: [LocalLoadingIndicator] in the space the content would fill. Its automation context is [id]
 * (com.anatero.cmp:automation-context), and the indicator's id `indicator`, so tests and probe can wait for it to go.
 */
@Composable
public fun LoadingState(modifier: Modifier = Modifier, id: String = "loading_state") {
    val label = stringResource(Res.string.state_loading)
    Box(modifier.fillMaxSize().automationContext(id).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Box(Modifier.automationId("indicator")) { LocalLoadingIndicator.current() }
    }
}

@Composable
private fun DefaultLoadingIndicator() {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SHOW_AFTER_MILLIS)
        shown = true
    }
    if (shown) CircularProgressIndicator()
}

private const val SHOW_AFTER_MILLIS = 300L

/**
 * The error state: what went wrong in one sentence, what to do, and Retry. When retrying won't help (not found,
 * not allowed) and the screen has a way out, [onLeave] adds "Go back". Automation ids, under the context [id]:
 * `title_text`, `message_text`, `retry_button` and `leave_button`, so the default Retry is `error_state_retry_button`.
 */
@Composable
public fun ErrorState(
    reason: ErrorReason,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onLeave: (() -> Unit)? = null,
    id: String = "error_state",
) {
    val (title, body) = reason.texts()
    StateMessage(title, body, modifier.automationContext(id)) {
        val dead = reason == ErrorReason.NotFound || reason == ErrorReason.NotAllowed
        if (dead && onLeave != null) {
            Button(onClick = onLeave, modifier = Modifier.automationButton("leave")) { Text(stringResource(Res.string.state_go_back)) }
            OutlinedButton(onClick = onRetry, modifier = Modifier.automationButton("retry")) { Text(stringResource(Res.string.state_retry)) }
        } else {
            Button(onClick = onRetry, modifier = Modifier.automationButton("retry")) { Text(stringResource(Res.string.state_retry)) }
        }
    }
}

/**
 * The offline state: the device is offline, nothing broke, and the screen reloads by itself once it's back.
 * Retry tries at once; while a try runs ([retrying]), the button shows progress. Automation ids, under the context
 * [id]: `title_text`, `message_text` and `retry_button`.
 */
@Composable
public fun OfflineState(retrying: Boolean, onRetry: () -> Unit, modifier: Modifier = Modifier, id: String = "offline_state") {
    StateMessage(stringResource(Res.string.state_offline_title), stringResource(Res.string.state_offline_body), modifier.automationContext(id)) {
        RetryButton(retrying, onRetry)
    }
}

/**
 * The state of a screen that couldn't load, for a `when` branch that takes either failure. Its automation context
 * is the one of the state it draws, `error_state` or `offline_state`, so a check can tell which failure it saw.
 */
@Composable
public fun FailureState(failure: ScreenState.Failure, onRetry: () -> Unit, modifier: Modifier = Modifier, onLeave: (() -> Unit)? = null) {
    when (failure) {
        is ScreenState.Error -> ErrorState(failure.reason, onRetry, modifier, onLeave)
        is ScreenState.Offline -> OfflineState(failure.retrying, onRetry, modifier)
    }
}

/**
 * A line over content that's still on screen when reloading it failed, with Retry. Shows nothing without a
 * [failure], so a screen can always place it above its content. Automation ids, under the context [id]:
 * `message_text` and `retry_button`.
 */
@Composable
public fun RefreshFailedBanner(
    failure: ScreenState.Failure?,
    refreshing: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    id: String = "refresh_failed_banner",
) {
    if (failure == null) return
    val text = stringResource(if (failure is ScreenState.Offline) Res.string.state_refresh_offline else Res.string.state_refresh_failed)
    Surface(modifier.fillMaxWidth().automationContext(id), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).padding(vertical = 8.dp).automationText("message"))
            TextButton(onClick = onRetry, enabled = !refreshing, modifier = Modifier.automationButton("retry")) {
                if (refreshing) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                else Text(stringResource(Res.string.state_retry))
            }
        }
    }
}

/** The banner for a [ScreenState.Content] that failed to reload; nothing for any other state. */
@Composable
public fun RefreshFailedBanner(state: ScreenState<*>, onRetry: () -> Unit, modifier: Modifier = Modifier, id: String = "refresh_failed_banner") {
    if (state is ScreenState.Content<*>) RefreshFailedBanner(state.failure, state.refreshing, onRetry, modifier, id)
}

@Composable
private fun RetryButton(retrying: Boolean, onRetry: () -> Unit) {
    Button(onClick = onRetry, enabled = !retrying, modifier = Modifier.automationButton("retry")) {
        if (retrying) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(stringResource(Res.string.state_retry), modifier = Modifier.padding(start = 8.dp))
        } else {
            Text(stringResource(Res.string.state_retry))
        }
    }
}

@Composable
private fun StateMessage(title: String, body: String, modifier: Modifier, actions: @Composable () -> Unit) {
    Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.automationText("title"))
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.automationText("message"),
            )
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
        }
    }
}

@Composable
private fun ErrorReason.texts(): Pair<String, String> {
    val (title, body) = when (this) {
        ErrorReason.NotFound -> Res.string.state_error_not_found_title to Res.string.state_error_not_found_body
        ErrorReason.NotAllowed -> Res.string.state_error_not_allowed_title to Res.string.state_error_not_allowed_body
        ErrorReason.Server -> Res.string.state_error_server_title to Res.string.state_error_server_body
        ErrorReason.Unknown -> Res.string.state_error_unknown_title to Res.string.state_error_unknown_body
    }
    return text(title) to text(body)
}

@Composable
private fun text(res: StringResource) = stringResource(res)

