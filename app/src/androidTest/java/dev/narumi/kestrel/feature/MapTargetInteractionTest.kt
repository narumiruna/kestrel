package dev.narumi.kestrel.feature

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.appString
import dev.narumi.kestrel.core.i18n.setAppContent
import dev.narumi.kestrel.core.library.LibraryItem
import dev.narumi.kestrel.core.library.LibraryItemKind
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.Place
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.feature.map.MapTargetContent
import dev.narumi.kestrel.ui.components.LocalMapThumbnailsEnabled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MapTargetInteractionTest {
    @get:Rule val composeRule = createComposeRule()

    private val previews = mutableListOf<LatLng>()
    private val ids = mutableListOf<String>()
    private var viewAll = 0
    private var dismissals = 0

    private fun showTargets(compact: Boolean = false) {
        composeRule.setAppContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalInspectionMode provides true,
                LocalMapThumbnailsEnabled provides true,
                LocalDensity provides if (compact) Density(density.density, fontScale = 2f) else density,
            ) {
                MaterialTheme {
                    Box(if (compact) Modifier.size(width = 320.dp, height = 240.dp) else Modifier) {
                        MapTargetContent(
                            items = listOf(favorite("a", 1.0), favorite("b", 3.0, lastUsedAt = 10)),
                            itemsLoading = false,
                            onApplyPoint = { previews += it },
                            onApplyItem = { ids += it.item.id },
                            onViewAllFavorites = { viewAll++ },
                            onDismiss = { dismissals++ },
                        )
                    }
                }
            }
        }
    }

    private fun openMenu() {
        val more = appString(R.string.more_actions_for, appString(R.string.nav_favorites))
        composeRule
            .onNodeWithContentDescription(more)
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
    }

    @Test
    fun switchingSourcesKeepsTheFilterAndBothInputsButOnlyValidCoordinatesCanPreview() {
        showTargets()
        val favorites = composeRule.onNodeWithText(appString(R.string.nav_favorites)).assertIsSelected().assertHeightIsAtLeast(48.dp)
        val coordinates = composeRule.onNodeWithText(appString(R.string.coordinates)).assertHeightIsAtLeast(48.dp)
        assertEquals(favorites.fetchSemanticsNode().boundsInRoot.width, coordinates.fetchSemanticsNode().boundsInRoot.width, 1f)
        composeRule.onNodeWithText(appString(R.string.preview_on_map)).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.view_all_favorites)).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.filter_routes)).assertDoesNotExist()
        composeRule.onNode(hasSetTextAction()).assertHeightIsAtLeast(48.dp).performTextReplacement("Park")
        openMenu()
        composeRule.onNodeWithText(appString(R.string.filter_all)).assertIsSelected()
        composeRule.onNodeWithText(appString(R.string.filter_routes)).performClick()
        composeRule.onNodeWithText(appString(R.string.no_matching_favorites)).assertExists()
        composeRule.onNodeWithText("© OpenStreetMap contributors").assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.coordinates)).performClick()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("91, 0")
        composeRule.onNodeWithText(appString(R.string.preview_on_map)).assertIsNotEnabled()
        composeRule.onNodeWithText(appString(R.string.nav_favorites)).performClick()
        composeRule.onNodeWithText("Park").assertExists()
        openMenu()
        composeRule.onNodeWithText(appString(R.string.filter_routes)).assertIsSelected()
        composeRule.onNodeWithText(appString(R.string.view_all_favorites)).performClick()
        composeRule.onNodeWithText(appString(R.string.coordinates)).performClick()
        composeRule.onNodeWithText("91, 0").assertExists()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("https://maps.google.com/?q=10.25,20.5")
        composeRule.onNodeWithText(appString(R.string.preview_on_map)).performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(1, viewAll)
            assertTrue(ids.isEmpty())
            assertEquals(listOf(LatLng(10.25, 20.5)), previews)
        }
    }

    @Test
    fun recentFavoritesKeepAttributionAndPreviewOnlyTheTappedIdWithoutTiles() {
        showTargets()
        composeRule.onNodeWithText(appString(R.string.map_parity_choose)).assertIsDisplayed()
        composeRule.onNodeWithText(appString(R.string.map_target_preview_only)).assertIsDisplayed()
        composeRule.onNodeWithText(appString(R.string.recent_favorites)).assertIsDisplayed()
        composeRule.onAllNodesWithText("© OpenStreetMap contributors").assertCountEquals(1)
        val recent = composeRule.onNodeWithText(appString(R.string.favorites_place_summary, "3.00000, 2.00000"))
        val older = composeRule.onNodeWithText(appString(R.string.favorites_place_summary, "1.00000, 2.00000"))
        assertTrue(recent.fetchSemanticsNode().boundsInRoot.top < older.fetchSemanticsNode().boundsInRoot.top)
        recent.assertHeightIsAtLeast(48.dp).performClick()
        composeRule.runOnIdle {
            assertEquals(listOf("b"), ids)
            assertTrue(previews.isEmpty())
            assertEquals(0, viewAll)
        }
    }

    @Test
    fun clearingSearchAndClosingNeverStartAPreview() {
        showTargets()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("missing")
        composeRule.onNodeWithText(appString(R.string.no_matching_favorites)).assertExists()
        composeRule.onNodeWithContentDescription(appString(R.string.clear_search)).assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithText("© OpenStreetMap contributors").assertIsDisplayed()
        composeRule
            .onNodeWithContentDescription(appString(R.string.map_close))
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.runOnIdle {
            assertEquals(1, dismissals)
            assertTrue(previews.isEmpty())
            assertTrue(ids.isEmpty())
        }
    }

    @Test
    fun shortWindowCanScrollToFocusedSearchAndCoordinateFields() {
        showTargets(compact = true)
        val list = composeRule.onNode(hasScrollToIndexAction())
        val field = composeRule.onNode(hasSetTextAction())
        list.performScrollToNode(hasSetTextAction())
        field.performClick().performTextReplacement("Park")
        field.performScrollTo().assertIsFocused().assertIsDisplayed()
        list.performScrollToNode(hasText(appString(R.string.coordinates)))
        composeRule.onNodeWithText(appString(R.string.coordinates)).performClick()
        list.performScrollToNode(hasSetTextAction())
        field.performClick().performTextReplacement("10.25, 20.5")
        field.performScrollTo().assertIsFocused().assertIsDisplayed()
        composeRule.runOnIdle {
            assertTrue(ids.isEmpty())
            assertTrue(previews.isEmpty())
        }
    }

    @Test
    fun largeTextInAShortWindowKeepsTheLastFavoriteAndCreditReachable() {
        showTargets(compact = true)
        val last = appString(R.string.favorites_place_summary, "1.00000, 2.00000")
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(last))
        composeRule.onNodeWithText("© OpenStreetMap contributors").assertIsDisplayed()
        composeRule.onNodeWithText(last).assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(listOf("a"), ids) }
    }

    private fun favorite(
        id: String,
        latitude: Double,
        lastUsedAt: Long? = null,
    ) = LibraryItemWithContent(
        item = LibraryItem(id = id, kind = LibraryItemKind.Place, sortOrder = 0, lastUsedAt = lastUsedAt, createdAt = 0, updatedAt = 0),
        name = "Park",
        kind = LibraryItemKind.Place,
        place = Place(id = id, name = "Park", lat = latitude, lng = 2.0, createdAt = 0, updatedAt = 0),
    )
}
