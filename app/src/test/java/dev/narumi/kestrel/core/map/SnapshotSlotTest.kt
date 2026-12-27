package dev.narumi.kestrel.core.map

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapshotSlotTest {
    private var created = 0

    private fun create(): Int = ++created

    @Test
    fun scrollingSkipsQueuedRowsButReusesTheRunningRenderer() =
        runBlocking {
            val slot = SnapshotSlot<Int>(this)
            val started = CompletableDeferred<Unit>()
            val finish = CompletableDeferred<Unit>()
            val first =
                async {
                    slot.render(::create) {
                        started.complete(Unit)
                        finish.await()
                        "old"
                    }
                }
            started.await()
            val skipped = async(start = CoroutineStart.UNDISPATCHED) { slot.render(::create) { error("off screen") } }
            val next = async(start = CoroutineStart.UNDISPATCHED) { slot.render(::create) { "new" } }
            first.cancelAndJoin()
            skipped.cancelAndJoin()
            assertFalse(next.isCompleted)
            finish.complete(Unit)
            assertEquals("new", next.await())
            repeat(100) { assertEquals(1, slot.render(::create) { it }) }
            slot.clear()
            assertEquals(2, slot.render(::create) { it })
        }

    @Test
    fun completedTileErrorsReuseTheRendererButStartFailureAndStopDiscardIt() =
        runBlocking {
            val slot = SnapshotSlot<Int>(this)
            repeat(100) { assertNull(slot.render<Int>(::create) { null }) }
            assertEquals(1, slot.render(::create) { it })
            assertNull(slot.render<Int>(::create) { error("failed to start") })
            assertEquals(2, slot.render(::create) { it })
            val started = CompletableDeferred<Unit>()
            val running =
                async {
                    slot.render<Int>(::create) {
                        started.complete(Unit)
                        awaitCancellation()
                    }
                }
            started.await()
            slot.clear()
            running.join()
            assertTrue(running.isCancelled)
            assertEquals(3, slot.render(::create) { it })
        }
}
