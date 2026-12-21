package com.anatero.kmp.mvi

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
class SnapshotsTest {
    private data class Box(val n: Int)

    @Test
    fun theSnapshotStaysTheSameObjectUntilTheStateChanges() = runTest(UnconfinedTestDispatcher()) {
        val states = MutableStateFlow(1)
        val snapshots = Snapshots(backgroundScope, states) { Box(it) }
        val first = snapshots.current()
        assertSame(first, snapshots.current())

        var calls = 0
        val stop = snapshots.subscribe { calls++ }
        states.value = 1
        assertSame(first, snapshots.current())
        states.value = 2
        assertEquals(Box(2), snapshots.current())
        assertEquals(1, calls)
        stop()
    }

    @Test
    fun collectsOnlyWhileSomeoneSubscribes() = runTest(UnconfinedTestDispatcher()) {
        var collectors = 0
        val source = MutableStateFlow(0)
        val states: StateFlow<Int> = source.onSubscription { collectors++ }
            .stateIn(backgroundScope, SharingStarted.WhileSubscribed(), 0)
        val snapshots = Snapshots(backgroundScope, states) { it }
        assertEquals(0, collectors)

        val stopA = snapshots.subscribe {}
        val stopB = snapshots.subscribe {}
        assertEquals(1, collectors)
        stopA()
        source.value = 5
        assertEquals(5, snapshots.current())
        stopB()
        source.value = 6
        assertEquals(5, snapshots.current())
    }
}
