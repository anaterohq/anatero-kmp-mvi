package com.anatero.cmp.mvi

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import com.anatero.kmp.mvi.ErrorReason
import com.anatero.kmp.mvi.ScreenState
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ScreenStatesIdsTest {

    @Test
    fun errorRetryHasAnId() = runComposeUiTest {
        var retries = 0
        setContent { ErrorState(ErrorReason.Server, onRetry = { retries++ }) }
        onNodeWithTag("error_state_title_text").assertExists()
        onNodeWithTag("error_state_message_text").assertExists()
        onNodeWithTag("error_state_retry_button").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun aDeadEndOffersGoBack() = runComposeUiTest {
        var left = false
        setContent { ErrorState(ErrorReason.NotFound, onRetry = {}, onLeave = { left = true }) }
        onNodeWithTag("error_state_leave_button").performClick()
        assertEquals(true, left)
        onNodeWithTag("error_state_retry_button").assertExists()
    }

    @Test
    fun offlineRetryShowsItsTry() = runComposeUiTest {
        setContent { OfflineState(retrying = true, onRetry = {}) }
        onNodeWithTag("offline_state_retry_button").assertIsNotEnabled()
    }

    @Test
    fun failureStateNamesWhichFailure() = runComposeUiTest {
        setContent { FailureState(ScreenState.Offline(), onRetry = {}) }
        onNodeWithTag("offline_state_title_text").assertExists()
    }

    @Test
    fun theBannerAndAGivenIdNameTheirParts() = runComposeUiTest {
        setContent { RefreshFailedBanner(ScreenState.Error(ErrorReason.Server), refreshing = false, onRetry = {}, id = "tasks_banner") }
        onNodeWithTag("tasks_banner_message_text").assertExists()
        onNodeWithTag("tasks_banner_retry_button").assertExists()
    }

    @Test
    fun loadingCanBeWaitedOn() = runComposeUiTest {
        setContent { LoadingState() }
        onNodeWithTag("loading_state_indicator").assertExists()
    }
}
