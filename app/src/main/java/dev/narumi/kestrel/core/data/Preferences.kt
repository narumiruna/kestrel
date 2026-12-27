package dev.narumi.kestrel.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class CameraSnapshot(
    val lat: Double,
    val lng: Double,
    val zoom: Double,
) : java.io.Serializable

@Serializable
data class FavoritesSortMode(
    val mode: Mode = Mode.Manual,
) {
    enum class Mode { Manual, Recent, Alphabetical }
}

@Serializable
data class RouteState(
    val lats: DoubleArray,
    val lngs: DoubleArray,
    val speedKmh: Double,
    val mode: String = "Once",
    // Persisted distance the MovementEngine had reached when this state was last written.
    // Defaults to 0.0 so older payloads (which never carried this field) decode as "start of route".
    val progressMeters: Double = 0.0,
    // PingPong direction at the time of the last write. Ignored by Once / Loop modes on restore.
    val forward: Boolean = true,
)

@Serializable
data class SinglePointState(
    val lat: Double,
    val lng: Double,
)

@Serializable
data class MockState(
    val mode: Mode,
    val single: SinglePointState? = null,
    val route: RouteState? = null,
) {
    enum class Mode { Idle, Single, Route }
}

@Serializable
data class StartupPreference(
    val mode: Mode = Mode.Last,
    val libraryItemId: String? = null,
) {
    enum class Mode { Last, Current, Favorite }
}

@Serializable
data class RandomRoutePreference(
    val defaultPointCount: Int = RECOMMENDED_POINT_COUNT,
    val defaultSpacingMeters: Double = RECOMMENDED_SPACING_METERS,
    val lastPointCount: Int? = null,
    val lastSpacingMeters: Double? = null,
) {
    companion object {
        const val MIN_POINT_COUNT = 2
        const val MAX_POINT_COUNT = 1000
        const val MIN_SPACING_METERS = 1.0
        const val MAX_SPACING_METERS = 10000.0
        const val RECOMMENDED_POINT_COUNT = 100
        const val RECOMMENDED_SPACING_METERS = 500.0
    }

    val effectivePointCount: Int get() = lastPointCount ?: defaultPointCount
    val effectiveSpacingMeters: Double get() = lastSpacingMeters ?: defaultSpacingMeters
    val usesLastSettings: Boolean get() = lastPointCount != null && lastSpacingMeters != null
}

@Serializable
data class MockPlaybackSettings(
    val progressWriteIntervalSeconds: Int = DEFAULT_PROGRESS_WRITE_INTERVAL_SECONDS,
) {
    fun normalized(): MockPlaybackSettings =
        copy(
            progressWriteIntervalSeconds =
                clampProgressWriteIntervalSeconds(progressWriteIntervalSeconds),
        )

    companion object {
        const val MIN_PROGRESS_WRITE_INTERVAL_SECONDS = 1
        const val MAX_PROGRESS_WRITE_INTERVAL_SECONDS = 60
        const val DEFAULT_PROGRESS_WRITE_INTERVAL_SECONDS = 5

        fun clampProgressWriteIntervalSeconds(seconds: Int): Int =
            seconds.coerceIn(
                MIN_PROGRESS_WRITE_INTERVAL_SECONDS,
                MAX_PROGRESS_WRITE_INTERVAL_SECONDS,
            )
    }
}

@Serializable
data class CloudSettings(
    val apiBaseUrl: String = DEFAULT_API_BASE_URL,
) {
    companion object {
        const val DEFAULT_API_BASE_URL = "https://kestrel.narumi.dev"
    }
}

@Serializable
data class RemoteControlSettings(
    val enabled: Boolean = false,
    val clientDeviceId: String? = null,
    val serverDeviceId: String? = null,
    val deviceName: String? = null,
    val registeredUserId: String? = null,
    val registeredSessionId: String? = null,
    val pendingAcks: List<RemoteControlPendingAck> = emptyList(),
)

@Serializable
data class RemoteControlPendingAck(
    val deviceId: String,
    val commandId: String,
    val clientDeviceId: String,
    val sessionId: String,
    val status: String,
    val userId: String? = null,
    val errorMessage: String? = null,
)

private val Context.prefStore by preferencesDataStore("kestrel_prefs")

private object Keys {
    val LAST_CAM_LAT = doublePreferencesKey("last_cam_lat")
    val LAST_CAM_LNG = doublePreferencesKey("last_cam_lng")
    val LAST_CAM_ZOOM = doublePreferencesKey("last_cam_zoom")
    val MAP_THUMBNAILS_ENABLED = booleanPreferencesKey("map_thumbnails_enabled")
    val FAVORITES_SORT_MODE = stringPreferencesKey("favorites_sort_mode_json")
    val MOCK_STATE = stringPreferencesKey("mock_state_json")
    val STARTUP_PREF = stringPreferencesKey("startup_pref_json")
    val RANDOM_ROUTE_PREF = stringPreferencesKey("random_route_pref_json")
    val MOCK_PLAYBACK_SETTINGS = stringPreferencesKey("mock_playback_settings_json")
    val CLOUD_SETTINGS = stringPreferencesKey("cloud_settings_json")
    val REMOTE_CONTROL_SETTINGS = stringPreferencesKey("remote_control_settings_json")
}

class KestrelPrefs internal constructor(
    private val store: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.applicationContext.prefStore)

    private val json = Json { ignoreUnknownKeys = true }

    val lastCamera: Flow<CameraSnapshot?> =
        store.data
            .map { it.toCamera() }
            .distinctUntilChanged()

    val mapThumbnailsEnabled: Flow<Boolean> =
        store.data
            .map { it[Keys.MAP_THUMBNAILS_ENABLED] ?: false }
            .distinctUntilChanged()

    val favoritesSortMode: Flow<FavoritesSortMode> =
        store.data
            .map { it[Keys.FAVORITES_SORT_MODE] }
            .distinctUntilChanged()
            .map { decodeFavoritesSortMode(it, json) }
    val mockState: Flow<MockState?> =
        store.data
            .map { it[Keys.MOCK_STATE] }
            .distinctUntilChanged()
            .map { decodeMockState(it, json) }
    val startupPreference: Flow<StartupPreference> =
        store.data
            .map { it[Keys.STARTUP_PREF] }
            .distinctUntilChanged()
            .map { decodeStartupPreference(it, json) }
    val randomRoutePreference: Flow<RandomRoutePreference> =
        store.data
            .map { it[Keys.RANDOM_ROUTE_PREF] }
            .distinctUntilChanged()
            .map { decodeRandomRoutePreference(it, json) }
    val mockPlaybackSettings: Flow<MockPlaybackSettings> =
        store.data
            .map { it[Keys.MOCK_PLAYBACK_SETTINGS] }
            .distinctUntilChanged()
            .map { decodeMockPlaybackSettings(it, json) }
    val cloudSettings: Flow<CloudSettings> =
        store.data
            .map { it[Keys.CLOUD_SETTINGS] }
            .distinctUntilChanged()
            .map { decodeCloudSettings(it, json) }
    val remoteControlSettings: Flow<RemoteControlSettings> =
        store.data
            .map { it[Keys.REMOTE_CONTROL_SETTINGS] }
            .distinctUntilChanged()
            .map { decodeRemoteControlSettings(it, json) }

    suspend fun setLastCamera(snap: CameraSnapshot) {
        store.edit {
            it[Keys.LAST_CAM_LAT] = snap.lat
            it[Keys.LAST_CAM_LNG] = snap.lng
            it[Keys.LAST_CAM_ZOOM] = snap.zoom
        }
    }

    suspend fun setMapThumbnailsEnabled(enabled: Boolean) {
        store.edit { it[Keys.MAP_THUMBNAILS_ENABLED] = enabled }
    }

    suspend fun setFavoritesSortMode(mode: FavoritesSortMode.Mode) {
        store.edit {
            it[Keys.FAVORITES_SORT_MODE] =
                json.encodePreservingUnknown(
                    FavoritesSortMode.serializer(),
                    FavoritesSortMode(mode),
                    it[Keys.FAVORITES_SORT_MODE],
                )
        }
    }

    suspend fun setStartupPreference(pref: StartupPreference) {
        store.edit {
            it[Keys.STARTUP_PREF] =
                json.encodePreservingUnknown(
                    StartupPreference.serializer(),
                    pref,
                    it[Keys.STARTUP_PREF],
                )
        }
    }

    suspend fun setRandomRouteDefaults(
        pointCount: Int,
        spacingMeters: Double,
    ) {
        store.edit { prefs ->
            val current = prefs.toRandomRoutePref(json)
            prefs[Keys.RANDOM_ROUTE_PREF] =
                json.encodePreservingUnknown(
                    RandomRoutePreference.serializer(),
                    current.copy(
                        defaultPointCount = pointCount,
                        defaultSpacingMeters = spacingMeters,
                    ),
                    prefs[Keys.RANDOM_ROUTE_PREF],
                )
        }
    }

    suspend fun setLastRandomRouteSettings(
        pointCount: Int,
        spacingMeters: Double,
    ) {
        store.edit { prefs ->
            val current = prefs.toRandomRoutePref(json)
            prefs[Keys.RANDOM_ROUTE_PREF] =
                json.encodePreservingUnknown(
                    RandomRoutePreference.serializer(),
                    current.copy(
                        lastPointCount = pointCount,
                        lastSpacingMeters = spacingMeters,
                    ),
                    prefs[Keys.RANDOM_ROUTE_PREF],
                )
        }
    }

    suspend fun resetRandomRoutePreference() {
        store.edit {
            it[Keys.RANDOM_ROUTE_PREF] =
                json.encodePreservingUnknown(
                    RandomRoutePreference.serializer(),
                    RandomRoutePreference(),
                    it[Keys.RANDOM_ROUTE_PREF],
                )
        }
    }

    suspend fun setProgressWriteIntervalSeconds(seconds: Int) {
        store.edit { prefs ->
            val current = prefs.toMockPlaybackSettings(json)
            prefs[Keys.MOCK_PLAYBACK_SETTINGS] =
                json.encodePreservingUnknown(
                    MockPlaybackSettings.serializer(),
                    current.copy(
                        progressWriteIntervalSeconds =
                            MockPlaybackSettings.clampProgressWriteIntervalSeconds(seconds),
                    ),
                    prefs[Keys.MOCK_PLAYBACK_SETTINGS],
                )
        }
    }

    suspend fun setMockState(state: MockState?) {
        store.edit {
            if (state == null) {
                it.remove(Keys.MOCK_STATE)
            } else {
                it[Keys.MOCK_STATE] =
                    json.encodePreservingUnknown(
                        MockState.serializer(),
                        state,
                        it[Keys.MOCK_STATE],
                    )
            }
        }
    }

    suspend fun setCloudApiBaseUrl(apiBaseUrl: String) {
        store.edit { prefs ->
            val current = prefs.toCloudSettings(json)
            prefs[Keys.CLOUD_SETTINGS] =
                json.encodePreservingUnknown(
                    CloudSettings.serializer(),
                    current.copy(apiBaseUrl = apiBaseUrl.trim()),
                    prefs[Keys.CLOUD_SETTINGS],
                )
        }
    }

    suspend fun setRemoteControlSettings(settings: RemoteControlSettings) {
        store.edit {
            it[Keys.REMOTE_CONTROL_SETTINGS] =
                json.encodePreservingUnknown(
                    RemoteControlSettings.serializer(),
                    settings,
                    it[Keys.REMOTE_CONTROL_SETTINGS],
                )
        }
    }

    suspend fun startupPreferenceValue(): StartupPreference = startupPreference.first()

    suspend fun cloudSettingsValue(): CloudSettings = cloudSettings.first()

    private fun Preferences.toCamera(): CameraSnapshot? {
        val lat = this[Keys.LAST_CAM_LAT] ?: return null
        val lng = this[Keys.LAST_CAM_LNG] ?: return null
        val zoom = this[Keys.LAST_CAM_ZOOM] ?: return null
        return CameraSnapshot(lat, lng, zoom)
    }

    private fun Preferences.toRandomRoutePref(json: Json): RandomRoutePreference = decodeRandomRoutePreference(this[Keys.RANDOM_ROUTE_PREF], json)

    private fun Preferences.toMockPlaybackSettings(json: Json): MockPlaybackSettings = decodeMockPlaybackSettings(this[Keys.MOCK_PLAYBACK_SETTINGS], json)

    private fun Preferences.toCloudSettings(json: Json): CloudSettings = decodeCloudSettings(this[Keys.CLOUD_SETTINGS], json)
}

private fun decodeFavoritesSortMode(
    raw: String?,
    json: Json,
): FavoritesSortMode =
    raw?.let {
        runCatching { json.decodeFromString(FavoritesSortMode.serializer(), it) }.getOrNull()
    } ?: FavoritesSortMode()

private fun decodeMockState(
    raw: String?,
    json: Json,
): MockState? =
    raw?.let {
        runCatching { json.decodeFromString(MockState.serializer(), it) }.getOrNull()
    }

private fun decodeStartupPreference(
    raw: String?,
    json: Json,
): StartupPreference =
    raw?.let {
        runCatching { json.decodeFromString(StartupPreference.serializer(), it) }.getOrNull()
    } ?: StartupPreference()

private fun decodeRandomRoutePreference(
    raw: String?,
    json: Json,
): RandomRoutePreference =
    raw?.let {
        runCatching { json.decodeFromString(RandomRoutePreference.serializer(), it) }.getOrNull()
    } ?: RandomRoutePreference()

private fun decodeMockPlaybackSettings(
    raw: String?,
    json: Json,
): MockPlaybackSettings =
    raw?.let {
        runCatching {
            json.decodeFromString(MockPlaybackSettings.serializer(), it).normalized()
        }.getOrNull()
    } ?: MockPlaybackSettings()

private fun decodeCloudSettings(
    raw: String?,
    json: Json,
): CloudSettings =
    raw?.let {
        runCatching { json.decodeFromString(CloudSettings.serializer(), it) }.getOrNull()
    } ?: CloudSettings()

private fun decodeRemoteControlSettings(
    raw: String?,
    json: Json,
): RemoteControlSettings =
    raw?.let {
        runCatching { json.decodeFromString(RemoteControlSettings.serializer(), it) }.getOrNull()
    } ?: RemoteControlSettings()
