package dev.narumi.kestrel.feature

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import dev.narumi.kestrel.core.data.FavoritesSortMode
import dev.narumi.kestrel.core.i18n.setAppContent
import dev.narumi.kestrel.core.library.LibraryItem
import dev.narumi.kestrel.core.library.LibraryItemKind
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.feature.favorites.FavoritesContent
import dev.narumi.kestrel.feature.favorites.FavoritesFilter
import dev.narumi.kestrel.ui.components.LocalMapThumbnailsEnabled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FavoritesScrollRestorationTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun loadingAfterTabReturnPreservesFirstVisibleIdAndOffset() {
        val rows =
            List(60) { index ->
                LibraryItemWithContent(
                    item = LibraryItem(id = "id-$index", kind = LibraryItemKind.Place, sortOrder = index, createdAt = 0, updatedAt = 0),
                    name = "Same",
                    kind = LibraryItemKind.Place,
                )
            }
        var active by mutableStateOf(true)
        var loading by mutableStateOf(false)
        val selections = mutableListOf<String>()
        rule.setAppContent {
            val tabs = rememberSaveableStateHolder()
            if (active) {
                tabs.SaveableStateProvider("favorites") {
                    CompositionLocalProvider(LocalMapThumbnailsEnabled provides false) {
                        Box(Modifier.height(320.dp)) {
                            FavoritesContent(
                                items = if (loading) emptyList() else rows,
                                visibleItems = if (loading) emptyList() else rows,
                                loading = loading,
                                query = "",
                                selectedFilter = FavoritesFilter.All,
                                sortMode = FavoritesSortMode.Mode.Manual,
                                operationMessage = null,
                                operationError = null,
                                operationBusy = false,
                                onQueryChange = {},
                                onFilterChange = {},
                                onSortModeChange = {},
                                onClearFilters = {},
                                onChooseOnMap = {},
                                onApply = { selections.add(it.item.id) },
                                onRename = {},
                                onEdit = {},
                                onMove = { _, _ -> },
                                onDelete = {},
                            )
                        }
                    }
                }
            }
        }
        rule.onNode(hasScrollAction()).performScrollToIndex(31).performSemanticsAction(SemanticsActions.ScrollBy) { assertTrue(it(0f, 24f)) }
        val first = rule.onAllNodes(hasText("Same") and hasClickAction()).onFirst()
        val offset = first.assertIsDisplayed().getUnclippedBoundsInRoot().top
        assertTrue(offset < 0.dp)
        first.performClick()
        rule.runOnIdle { active = false }
        rule.runOnIdle {
            loading = true
            active = true
        }
        rule.onNode(hasText("Same")).assertDoesNotExist()
        rule.runOnIdle { loading = false }
        assertEquals(offset, first.assertIsDisplayed().getUnclippedBoundsInRoot().top)
        first.performClick()
        rule.runOnIdle { assertEquals(listOf("id-30", "id-30"), selections) }
    }
}
