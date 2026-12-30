package dev.narumi.kestrel.feature.favorites

import dev.narumi.kestrel.core.library.RoutePreview
import dev.narumi.kestrel.core.location.LatLng
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VisibleRoutesTest {
    @Test
    fun queriesDistinctVisibleRevisionsInBoundedBatchesWithThumbnails() =
        runBlocking {
            val visible = List(67) { "r$it" }
            val batches = mutableListOf<List<String>>()
            val line = listOf(LatLng(0.0, 0.0), LatLng(1.0, 1.0))
            val previews =
                flowOf(visible + visible.first())
                    .visiblePreviews(includePoints = true) { ids, includePoints ->
                        assertTrue(includePoints)
                        batches.add(ids)
                        flowOf(ids.associateWith { RoutePreview(1.0, line) })
                    }.single()
            assertEquals(listOf(32, 32, 3), batches.map { it.size })
            assertEquals(visible, batches.flatten())
            assertEquals(visible.toSet(), previews.keys)
            assertTrue(previews.values.all { it.points == line })
        }

    @Test
    fun offscreenQueriesStopAndAnEmptyViewportRetainsNothing() =
        runBlocking {
            val visible = MutableStateFlow(listOf("one"))
            val events = mutableListOf<String>()
            val results = mutableListOf<Set<String>>()
            withTimeout(5000) {
                visible
                    .visiblePreviews(includePoints = false) { ids, includePoints ->
                        assertTrue(!includePoints)
                        val id = ids.single()
                        flow {
                            events.add("start:$id")
                            try {
                                emit(mapOf(id to RoutePreview(1.0, emptyList())))
                                awaitCancellation()
                            } finally {
                                events.add("stop:$id")
                            }
                        }
                    }.take(3)
                    .collect { previews ->
                        results.add(previews.keys)
                        visible.value = if ("one" in previews) listOf("two") else emptyList()
                    }
            }
            assertEquals(listOf(setOf("one"), setOf("two"), emptySet()), results)
            assertEquals(listOf("start:one", "stop:one", "start:two", "stop:two"), events)
        }
}
