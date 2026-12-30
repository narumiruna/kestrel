package dev.narumi.kestrel.feature.favorites

import dev.narumi.kestrel.AppDestinations
import dev.narumi.kestrel.afterFavoriteLoaded
import dev.narumi.kestrel.core.library.LibraryItem
import dev.narumi.kestrel.core.library.LibraryItemKind
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteSelectionTest {
    private fun favorite(id: String) =
        LibraryItemWithContent(
            item = LibraryItem(id = id, kind = LibraryItemKind.Place, sortOrder = 0, createdAt = 0, updatedAt = 0),
            name = "Same",
            kind = LibraryItemKind.Place,
        )

    @Test
    fun lateDatabaseResultCannotReplaceANewerSelectionOrReopenADismissedSheet() =
        runBlocking {
            for (next in listOf("second", null)) {
                val results = mutableListOf<String?>()
                coroutineScope {
                    val started = CompletableDeferred<Unit>()
                    val release = CompletableDeferred<Unit>()
                    val selection =
                        FavoriteSelection(this, { id ->
                            if (id == "first") {
                                started.complete(Unit)
                                withContext(NonCancellable) { release.await() }
                            }
                            favorite(id)
                        }) { results.add(it?.item?.id) }
                    selection.select("first")
                    started.await()
                    if (next != null) selection.select(next) else selection.cancel()
                    release.complete(Unit)
                }
                assertEquals(listOfNotNull(next), results)
            }
        }

    @Test
    fun navigationBeforeDisposalWinsOverAPendingFavoriteRead() =
        runBlocking {
            for (tab in AppDestinations.entries) {
                var destination = AppDestinations.FAVORITES
                var pendingPreview: LibraryItemWithContent? = null
                val started = CompletableDeferred<Unit>()
                val result = CompletableDeferred<LibraryItemWithContent>()
                coroutineScope {
                    val selection =
                        FavoriteSelection(this, {
                            started.complete(Unit)
                            result.await()
                        }) { item ->
                            destination = destination.afterFavoriteLoaded { pendingPreview = item }
                        }
                    selection.select("first")
                    started.await()
                    destination = tab
                    result.complete(favorite("first"))
                }
                val stillInFavorites = tab == AppDestinations.FAVORITES
                assertEquals(if (stillInFavorites) AppDestinations.HOME else tab, destination)
                assertEquals(if (stillInFavorites) "first" else null, pendingPreview?.item?.id)
            }
        }

    @Test
    fun deletedItemReportsUnavailableInsteadOfReusingThePreviousPreview() =
        runBlocking {
            val results = mutableListOf<LibraryItemWithContent?>()
            coroutineScope {
                val selection = FavoriteSelection(this, { null }) { results.add(it) }
                selection.select("removed")
            }
            assertEquals(listOf(null), results)
        }
}
