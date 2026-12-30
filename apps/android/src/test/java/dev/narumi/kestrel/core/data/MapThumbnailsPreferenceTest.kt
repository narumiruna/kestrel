package dev.narumi.kestrel.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MapThumbnailsPreferenceTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun thumbnailsRequireOptInAndDoNotChangeFavoriteSorting() =
        runBlocking {
            val job = SupervisorJob()
            val store =
                PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
                    folder.root.resolve("test.preferences_pb")
                }
            try {
                val prefs = KestrelPrefs(store)
                assertFalse(prefs.mapThumbnailsEnabled.first())
                prefs.setFavoritesSortMode(FavoritesSortMode.Mode.Recent)
                assertFalse(KestrelPrefs(store).mapThumbnailsEnabled.first())

                prefs.setMapThumbnailsEnabled(true)
                assertTrue(KestrelPrefs(store).mapThumbnailsEnabled.first())
                prefs.setMapThumbnailsEnabled(false)
                assertFalse(KestrelPrefs(store).mapThumbnailsEnabled.first())
                assertEquals(FavoritesSortMode.Mode.Recent, prefs.favoritesSortMode.first().mode)
            } finally {
                job.cancelAndJoin()
            }
        }
}
