package dev.narumi.kestrel.feature.favorites

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.FavoritesSortMode
import dev.narumi.kestrel.core.data.KestrelPrefs
import dev.narumi.kestrel.core.data.StartupPreference
import dev.narumi.kestrel.core.i18n.UiMessage
import dev.narumi.kestrel.core.i18n.coordinates
import dev.narumi.kestrel.core.i18n.displayNumber
import dev.narumi.kestrel.core.i18n.labelResource
import dev.narumi.kestrel.core.library.LibraryEntry
import dev.narumi.kestrel.core.library.LibraryItemKind
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.LibraryRepository
import dev.narumi.kestrel.core.library.RoutePreview
import dev.narumi.kestrel.core.library.description
import dev.narumi.kestrel.core.library.isStartupFavoriteItem
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.core.location.parseCoordInput
import dev.narumi.kestrel.core.map.ThumbnailRenderer
import dev.narumi.kestrel.ui.components.KestrelIcon
import dev.narumi.kestrel.ui.components.MapThumbnail
import dev.narumi.kestrel.ui.components.PersistedActionResult
import dev.narumi.kestrel.ui.components.rememberThumbnailRenderer
import dev.narumi.kestrel.ui.components.runPersistedAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun FavoritesScreen(
    modifier: Modifier = Modifier,
    onApplyToMap: (LibraryItemWithContent) -> Unit = {},
    onChooseOnMap: () -> Unit = {},
    activeItemId: String? = null,
) {
    val context = LocalContext.current
    val prefs = remember { KestrelPrefs(context) }
    val startup by prefs.startupPreference.collectAsStateWithLifecycle(initialValue = null)
    FavoritesLibrary(
        libraryRepository = remember { LibraryRepository.getInstance(context) },
        startup = startup,
        onApplyToMap = onApplyToMap,
        activeItemId = activeItemId,
        onChooseOnMap = onChooseOnMap,
        modifier = modifier,
    )
}

private data class FavoriteDialog(
    val itemId: String,
    val action: FavoriteRowAction,
) : java.io.Serializable

private class FavoriteOperations(
    private val scope: CoroutineScope,
    savedDialog: MutableState<FavoriteDialog?>,
    savedMessage: MutableState<UiMessage?>,
    savedError: MutableState<UiMessage?>,
) {
    var dialog by savedDialog
        private set
    var message by savedMessage
        private set
    var error by savedError
        private set
    var busy by mutableStateOf(false)
        private set

    fun dismiss() {
        if (!busy) {
            dialog = null
            error = null
        }
    }

    fun save(
        successMessage: UiMessage,
        block: suspend () -> Unit,
    ) {
        if (busy) return
        busy = true
        message = null
        error = null
        scope.launch {
            try {
                when (
                    val result =
                        runPersistedAction(
                            failureMessage =
                                UiMessage(R.string.could_not_update_favorites_your_previous_saved_value_is_unchanged_try_ag),
                            block = block,
                        )
                ) {
                    PersistedActionResult.Success -> {
                        message = successMessage
                        dialog = null
                    }

                    is PersistedActionResult.Failure -> {
                        error = result.message
                    }
                }
            } finally {
                busy = false
            }
        }
    }

    fun openDialog(
        item: LibraryEntry,
        action: FavoriteRowAction,
    ) {
        if (busy || dialog != null) return
        error = null
        message = null
        dialog = FavoriteDialog(item.item.id, action)
    }
}

@Composable
private fun rememberFavoriteOperations(): FavoriteOperations {
    val scope = rememberCoroutineScope()
    val dialog = rememberSaveable { mutableStateOf<FavoriteDialog?>(null) }
    val message = rememberSaveable { mutableStateOf<UiMessage?>(null) }
    val error = rememberSaveable { mutableStateOf<UiMessage?>(null) }
    return remember(scope) { FavoriteOperations(scope, dialog, message, error) }
}

@Composable
internal fun FavoritesLibrary(
    libraryRepository: LibraryRepository,
    startup: StartupPreference?,
    onApplyToMap: (LibraryItemWithContent) -> Unit,
    onChooseOnMap: () -> Unit,
    modifier: Modifier = Modifier,
    activeItemId: String? = null,
) {
    val context = LocalContext.current
    val operations = rememberFavoriteOperations()
    val selection =
        if (!operations.busy && operations.dialog == null) {
            rememberFavoriteSelection(libraryRepository) {
                if (!operations.busy && operations.dialog == null) onApplyToMap(it)
            }
        } else {
            null
        }
    val loadedItems by libraryRepository.summaries.collectAsStateWithLifecycle(initialValue = null)
    val savedSort by libraryRepository.sortMode.collectAsStateWithLifecycle(initialValue = null)
    val items = loadedItems.orEmpty()
    val sortMode = savedSort?.mode ?: FavoritesSortMode.Mode.Manual
    var selectedFilter by rememberSaveable { mutableStateOf(FavoritesFilter.All) }
    var query by rememberSaveable { mutableStateOf("") }
    val locale = LocalConfiguration.current.locales[0]
    val visibleItems =
        remember(items, query, selectedFilter, sortMode, locale) {
            visibleFavorites(items, query, selectedFilter, sortMode, locale)
        }

    FavoriteDialogHost(
        request = operations.dialog,
        items = loadedItems,
        startup = startup,
        repository = libraryRepository,
        saving = operations.busy,
        error = operations.error?.resolve(context),
        onSave = operations::save,
        onDismiss = operations::dismiss,
    )

    FavoritesContent(
        modifier = modifier,
        activeItemId = activeItemId,
        reader = libraryRepository,
        items = items,
        visibleItems = visibleItems,
        loading = loadedItems == null || savedSort == null || startup == null,
        query = query,
        selectedFilter = selectedFilter,
        sortMode = sortMode,
        operationMessage = operations.message?.resolve(context),
        operationError = if (operations.dialog == null) operations.error?.resolve(context) else null,
        operationBusy = operations.busy,
        onQueryChange = { query = it },
        onFilterChange = { selectedFilter = it },
        onClearFilters = {
            query = ""
            selectedFilter = FavoritesFilter.All
        },
        onSortModeChange = { mode ->
            operations.save(UiMessage(R.string.sorted_favorites)) {
                libraryRepository.setSortMode(mode)
            }
        },
        onChooseOnMap = onChooseOnMap,
        onApply = { selection?.select(it.item.id) },
        onRename = { operations.openDialog(it, FavoriteRowAction.Rename) },
        onEdit = {
            operations.openDialog(it, if (it.kind == LibraryItemKind.Place) FavoriteRowAction.EditCoordinates else FavoriteRowAction.EditRoute)
        },
        onMove = { item, toIndex ->
            operations.save(UiMessage(R.string.moved_1_s, listOf(item.name))) {
                libraryRepository.reorderItem(item.item.id, toIndex)
            }
        },
        onDelete = { operations.openDialog(it, FavoriteRowAction.Delete) },
    )
}

@Composable
private fun FavoriteDialogHost(
    request: FavoriteDialog?,
    items: List<LibraryEntry>?,
    startup: StartupPreference?,
    repository: LibraryRepository,
    saving: Boolean,
    error: String?,
    onSave: (UiMessage, suspend () -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    if (request == null || items == null || startup == null) return
    val item = items.firstOrNull { it.item.id == request.itemId }
    if (item == null || !item.supports(request.action)) {
        LaunchedEffect(request, saving) { if (!saving) onDismiss() }
    } else {
        FavoriteManagementDialog(item, request.action, startup, repository, saving, error, onSave, onDismiss)
    }
}

private fun LibraryEntry.supports(action: FavoriteRowAction): Boolean =
    when (action) {
        FavoriteRowAction.EditCoordinates -> place?.id?.let { it == item.placeId } == true
        FavoriteRowAction.EditRoute -> route?.id?.let { it == item.routeId } == true
        else -> true
    }

@Composable
private fun FavoriteManagementDialog(
    item: LibraryEntry,
    action: FavoriteRowAction,
    startup: StartupPreference,
    repository: LibraryRepository,
    saving: Boolean,
    error: String?,
    onSave: (UiMessage, suspend () -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    when (action) {
        FavoriteRowAction.Delete -> {
            ConfirmDeleteFavoriteDialog(
                item = item,
                preview = deletionPreview(repository, item.route?.currentRevisionId),
                resetsStartup = isStartupFavoriteItem(startup, item.item.id),
                synced = item.item.remoteId != null,
                saving = saving,
                error = error,
                onConfirm = {
                    onSave(UiMessage(R.string.deleted_1_s, listOf(item.name))) {
                        repository.removeItem(item.item.id)
                    }
                },
                onDismiss = onDismiss,
            )
        }

        FavoriteRowAction.Rename -> {
            var name by rememberSaveable(item.item.id) { mutableStateOf(item.name) }
            RenameFavoriteDialog(
                name = name,
                saving = saving,
                error = error,
                onNameChange = { name = it },
                onConfirm = {
                    val newName = name.trim()
                    onSave(UiMessage(R.string.renamed_favorite_to_1_s, listOf(newName))) {
                        repository.renameItem(item.item.id, newName)
                    }
                },
                onDismiss = onDismiss,
            )
        }

        FavoriteRowAction.EditCoordinates -> {
            val place = item.place ?: return
            var input by rememberSaveable(item.item.id) { mutableStateOf(coordinates(place.lat, place.lng)) }
            EditPointDialog(
                input = input,
                saving = saving,
                error = error,
                onInputChange = { input = it },
                onConfirm = { point ->
                    onSave(UiMessage(R.string.saved_coordinates_for_1_s, listOf(item.name))) {
                        repository.updatePlace(place.id, point.lat, point.lng)
                    }
                },
                onDismiss = onDismiss,
            )
        }

        FavoriteRowAction.EditRoute -> {
            val route = item.route ?: return
            var speedText by rememberSaveable(item.item.id) { mutableStateOf(route.defaultSpeedKmh.toString()) }
            var mode by rememberSaveable(item.item.id) {
                mutableStateOf(MovementEngine.Mode.entries.firstOrNull { it.name == route.mode } ?: MovementEngine.Mode.Once)
            }
            EditRouteDialog(
                speedText = speedText,
                routeMode = mode,
                saving = saving,
                error = error,
                onSpeedTextChange = { speedText = it },
                onRouteModeChange = { mode = it },
                onConfirm = { speed, selectedMode ->
                    onSave(UiMessage(R.string.saved_route_settings_for_1_s, listOf(item.name))) {
                        repository.updateRouteParams(route.id, speed, selectedMode.name)
                    }
                },
                onDismiss = onDismiss,
            )
        }

        else -> {
            kotlin.error("Not a dialog action: $action")
        }
    }
}

@Composable
internal fun FavoriteRow(
    item: LibraryEntry,
    renderer: ThumbnailRenderer? = rememberThumbnailRenderer(),
    preview: RoutePreview? = null,
    enabled: Boolean = true,
    playing: Boolean = false,
    canReorder: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onApply: () -> Unit,
    onRename: () -> Unit,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    var menuExpanded by remember(item.item.id, enabled) { mutableStateOf(false) }
    val actions = favoriteRowActions(item.kind, canReorder, canMoveUp, canMoveDown)
    val details = favoriteSummary(item, preview)
    val summary = if (playing) stringResource(R.string.speed_and_mode, stringResource(R.string.map_current), details) else details
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = stringResource(actions.direct.single().label()),
                    onClick = onApply,
                ).padding(vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (renderer != null) {
            MapThumbnail(
                points = remember(item, preview) { item.thumbnailPoints(preview) },
                renderer = renderer,
                modifier = Modifier.padding(end = 13.dp).size(67.dp).clip(favoritesShape),
            )
        }
        FavoriteRowDetails(item.name, summary, modifier = Modifier.weight(1f))
        Box {
            IconButton(
                onClick = { menuExpanded = true },
                enabled = enabled,
                modifier = Modifier.size(48.dp).semantics { stateDescription = summary },
            ) {
                KestrelIcon(
                    Icons.Filled.MoreHoriz,
                    contentDescription = favoriteMoreActionsLabel(item.name).resolve(context),
                    tint = MaterialTheme.colorScheme.favoritesMuted,
                    size = 23.dp,
                )
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                actions.overflow.forEach { action ->
                    DropdownMenuItem(
                        text = { Text(stringResource(action.label())) },
                        enabled = enabled && item.supports(action),
                        onClick = {
                            menuExpanded = false
                            when (action) {
                                FavoriteRowAction.EditCoordinates, FavoriteRowAction.EditRoute -> onEdit()
                                FavoriteRowAction.Rename -> onRename()
                                FavoriteRowAction.MoveUp -> onMoveUp()
                                FavoriteRowAction.MoveDown -> onMoveDown()
                                FavoriteRowAction.Delete -> onDelete()
                                FavoriteRowAction.Apply -> error("Preview is not a menu action")
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoriteRowDetails(
    name: String,
    summary: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            fontSize = 17.sp,
            lineHeight = 23.sp,
            color = MaterialTheme.colorScheme.favoritesInk,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = summary,
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.08.sp,
            color = MaterialTheme.colorScheme.favoritesMuted,
        )
    }
}

@Composable
private fun favoriteSummary(
    item: LibraryEntry,
    preview: RoutePreview?,
): String {
    val context = LocalContext.current
    return when (item.kind) {
        LibraryItemKind.Place -> {
            stringResource(R.string.favorites_place_summary, item.description(context))
        }

        LibraryItemKind.Route -> {
            val meters = remember(item, preview) { item.previewDistance(preview) }
            val distance =
                if (meters == null) {
                    "—"
                } else if (meters >= 1000.0) {
                    val kilometers = String.format(LocalConfiguration.current.locales[0], "%.2f", meters / 1000.0)
                    stringResource(R.string.display_kilometers, kilometers)
                } else {
                    stringResource(R.string.display_meters, context.displayNumber(meters, 0))
                }
            val count = LocalResources.current.getQuantityString(R.plurals.favorites_route_points, item.pointCount, context.displayNumber(item.pointCount, 0))
            stringResource(R.string.route_details, stringResource(R.string.route), distance, count)
        }
    }
}

@Composable
private fun deletionPreview(
    repository: LibraryRepository,
    revision: String?,
): RoutePreview? {
    if (revision == null) return null
    return remember(repository, revision) { repository.observeRoutePreviews(listOf(revision), false) }
        .collectAsStateWithLifecycle(emptyMap())
        .value[revision]
}

@Composable
private fun ConfirmDeleteFavoriteDialog(
    item: LibraryEntry,
    preview: RoutePreview?,
    resetsStartup: Boolean,
    synced: Boolean,
    saving: Boolean,
    error: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_favorite)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = favoriteSummary(item, preview),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = stringResource(favoriteDeletionMessage(item.kind, synced)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (resetsStartup) {
                    Text(
                        text = resources.getString(R.string.app_opening_will_return_to_the_last_map_view),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, enabled = !saving) {
                Text(if (saving) resources.getString(R.string.deleting) else resources.getString(R.string.delete))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun RenameFavoriteDialog(
    name: String,
    saving: Boolean,
    error: String?,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    val trimmedNameIsEmpty = name.trim().isEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_favorite)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = { Text(stringResource(R.string.name)) },
                    supportingText = { Text(stringResource(R.string.names_do_not_have_to_be_unique)) },
                    singleLine = true,
                    enabled = !saving,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !trimmedNameIsEmpty && !saving, onClick = onConfirm) {
                Text(if (saving) resources.getString(R.string.renaming) else resources.getString(R.string.rename))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun EditPointDialog(
    input: String,
    saving: Boolean,
    error: String?,
    onInputChange: (String) -> Unit,
    onConfirm: (LatLng) -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    val parsed = parseCoordInput(input)
    val showInvalid = input.isNotBlank() && parsed == null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_coordinates)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    label = { Text(stringResource(R.string.coordinates)) },
                    supportingText = {
                        if (showInvalid) Text(stringResource(R.string.enter_valid_latitude_and_longitude_values))
                    },
                    isError = showInvalid,
                    singleLine = true,
                    enabled = !saving,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = parsed != null && !saving, onClick = { parsed?.let(onConfirm) }) {
                Text(if (saving) resources.getString(R.string.saving) else resources.getString(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun EditRouteDialog(
    speedText: String,
    routeMode: MovementEngine.Mode,
    saving: Boolean,
    error: String?,
    onSpeedTextChange: (String) -> Unit,
    onRouteModeChange: (MovementEngine.Mode) -> Unit,
    onConfirm: (Double, MovementEngine.Mode) -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    val speed = speedText.toDoubleOrNull()
    val valid = speed != null && speed.isFinite() && speed > 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_route)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = speedText,
                    onValueChange = { v -> onSpeedTextChange(v.filter { it.isDigit() || it == '.' }) },
                    label = { Text(stringResource(R.string.speed_km_h)) },
                    isError = speedText.isNotBlank() && !valid,
                    singleLine = true,
                    enabled = !saving,
                )
                MovementEngine.Mode.entries.forEach { mode ->
                    TextButton(onClick = { onRouteModeChange(mode) }, enabled = !saving) {
                        Text(if (mode == routeMode) resources.getString(R.string.message_1_s, (mode.label()).toString()) else mode.label())
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = valid && !saving, onClick = { speed?.let { onConfirm(it, routeMode) } }) {
                Text(if (saving) resources.getString(R.string.saving) else resources.getString(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun MovementEngine.Mode.label(): String = stringResource(labelResource())
