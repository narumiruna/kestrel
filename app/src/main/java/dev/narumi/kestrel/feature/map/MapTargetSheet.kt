package dev.narumi.kestrel.feature.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.FavoritesSortMode
import dev.narumi.kestrel.core.i18n.displayNumber
import dev.narumi.kestrel.core.library.LibraryEntry
import dev.narumi.kestrel.core.library.LibraryItemKind
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.LibraryReader
import dev.narumi.kestrel.core.library.RoutePreview
import dev.narumi.kestrel.core.library.description
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.parseCoordInput
import dev.narumi.kestrel.core.map.ThumbnailRenderer
import dev.narumi.kestrel.feature.favorites.FavoritesFilter
import dev.narumi.kestrel.feature.favorites.favoriteDistanceMeters
import dev.narumi.kestrel.feature.favorites.label
import dev.narumi.kestrel.feature.favorites.previewDistance
import dev.narumi.kestrel.feature.favorites.rememberFavoriteSelection
import dev.narumi.kestrel.feature.favorites.rowKey
import dev.narumi.kestrel.feature.favorites.thumbnailPoints
import dev.narumi.kestrel.feature.favorites.visibleFavorites
import dev.narumi.kestrel.feature.favorites.visibleRoutes
import dev.narumi.kestrel.ui.components.KestrelIcon
import dev.narumi.kestrel.ui.components.KestrelIcons
import dev.narumi.kestrel.ui.components.MapThumbnail
import dev.narumi.kestrel.ui.components.MapThumbnailCredit
import dev.narumi.kestrel.ui.components.rememberThumbnailRenderer
import dev.narumi.kestrel.ui.theme.MistSurface

internal val ColorScheme.mapPreviewAccent: Color
    get() = if (surface == MistSurface) Color(0xFF174FBC) else primary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoToSheet(
    reader: LibraryReader,
    sheetState: SheetState,
    items: List<LibraryEntry>,
    itemsLoading: Boolean,
    onApplyPoint: (LatLng) -> Unit,
    onApplyItem: (LibraryItemWithContent) -> Unit,
    onViewAllFavorites: () -> Unit,
    onDismiss: () -> Unit,
) {
    MapPreviewSheet(sheetState, onDismiss) {
        MapTargetContent(items, itemsLoading, onApplyPoint, onApplyItem, onViewAllFavorites, onDismiss, reader)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapPreviewSheet(
    sheetState: SheetState,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val windowHeight =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.height
                .toDp()
        }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = Color(0x5909162F),
        dragHandle = null,
    ) {
        Box(modifier = Modifier.fillMaxWidth().imePadding().heightIn(max = windowHeight * 0.9f)) {
            content()
        }
    }
}

@Composable
internal fun MapPreviewHeader(
    title: String,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontSize = 22.sp,
            lineHeight = 29.sp,
            letterSpacing = (-0.33).sp,
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
            KestrelIcon(KestrelIcons.Dismiss, stringResource(R.string.map_close), size = 23.dp)
        }
    }
}

@Composable
internal fun MapTargetContent(
    items: List<LibraryEntry>,
    itemsLoading: Boolean,
    onApplyPoint: (LatLng) -> Unit,
    onApplyItem: (LibraryItemWithContent) -> Unit,
    onViewAllFavorites: () -> Unit,
    onDismiss: () -> Unit = {},
    reader: LibraryReader? = null,
) {
    var showCoordinates by rememberSaveable { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(FavoritesFilter.All) }
    val locale = LocalResources.current.configuration.locales[0]
    val favorites =
        remember(items, query, filter, locale) {
            visibleFavorites(items, query, filter, FavoritesSortMode.Mode.Recent, locale)
        }
    val renderer = if (!showCoordinates && !itemsLoading && favorites.isNotEmpty()) rememberThumbnailRenderer() else null
    val selection = if (reader != null && !showCoordinates) rememberFavoriteSelection(reader, onApplyItem) else null
    val showCredit = renderer != null
    val listState = rememberLazyListState()
    val previews = visibleRoutes(reader, if (showCoordinates) emptyList() else favorites, listState, renderer != null)
    Column(modifier = Modifier.fillMaxWidth()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = if (showCredit) 0.dp else 32.dp),
        ) {
            item {
                MapPreviewHeader(stringResource(R.string.map_parity_choose)) {
                    selection?.cancel()
                    onDismiss()
                }
                TargetSources(showCoordinates) {
                    if (it) selection?.cancel()
                    showCoordinates = it
                }
            }
            if (showCoordinates) {
                item { CoordinatePreview(input, onInputChange = { input = it }, onApplyPoint = onApplyPoint) }
            } else {
                item {
                    RecentFavoritesHeader(filter, onFilterChange = { filter = it }) {
                        selection?.cancel()
                        onViewAllFavorites()
                    }
                    TargetField(query, { query = it }, stringResource(R.string.search_favorites), search = true)
                }
                val message =
                    when {
                        itemsLoading -> R.string.loading_favorites
                        items.isEmpty() -> R.string.no_favorites_yet
                        favorites.isEmpty() -> R.string.no_matching_favorites
                        else -> null
                    }
                if (message != null) {
                    item { Text(stringResource(message), modifier = Modifier.padding(horizontal = 3.dp, vertical = 12.dp)) }
                } else {
                    itemsIndexed(favorites, key = { _, favorite -> favorite.rowKey() }) { index, favorite ->
                        if (index > 0) HorizontalDivider(modifier = Modifier.padding(horizontal = 3.dp))
                        GoToFavoriteRow(favorite, renderer, previews[favorite.route?.currentRevisionId]) {
                            if (selection != null) {
                                selection.select(favorite.item.id)
                            } else if (favorite is LibraryItemWithContent) {
                                onApplyItem(favorite)
                            }
                        }
                    }
                }
            }
        }
        if (showCredit) {
            MapThumbnailCredit(modifier = Modifier.align(Alignment.CenterHorizontally).minimumInteractiveComponentSize())
        }
    }
}

@Composable
private fun TargetSources(
    showCoordinates: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Text(
        text = stringResource(R.string.map_target_preview_only),
        modifier = Modifier.padding(start = 3.dp, end = 3.dp, bottom = 13.dp),
        style = MaterialTheme.typography.bodyMedium,
        lineHeight = 19.sp,
        color = colors.onSurfaceVariant,
    )
    Row(
        modifier =
            Modifier
                .padding(horizontal = 3.dp)
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .background(colors.surfaceContainerLow, shape)
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        listOf(R.string.nav_favorites, R.string.coordinates).forEach { label ->
            val coordinates = label == R.string.coordinates
            val active = showCoordinates == coordinates
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 48.dp)
                        .clip(shape)
                        .then(if (active) Modifier.background(colors.primaryContainer).border(1.5.dp, colors.mapPreviewAccent, shape) else Modifier)
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(coordinates) })
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (active) colors.mapPreviewAccent else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun CoordinatePreview(
    input: String,
    onInputChange: (String) -> Unit,
    onApplyPoint: (LatLng) -> Unit,
) {
    val parsed = parseCoordInput(input)
    val errorMessage = if (input.isNotBlank() && parsed == null) stringResource(R.string.enter_valid_latitude_and_longitude_values) else null
    val label = stringResource(R.string.coordinates_or_maps_url)
    Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, modifier = Modifier.padding(horizontal = 3.dp), style = MaterialTheme.typography.labelLarge)
        TargetField(input, onInputChange, label, errorMessage = errorMessage)
        Text(
            text = errorMessage ?: stringResource(R.string.coordinate_decimal_hint),
            modifier = Modifier.padding(horizontal = 3.dp),
            color = if (errorMessage != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(
            onClick = { parsed?.let(onApplyPoint) },
            enabled = parsed != null,
            modifier = Modifier.align(Alignment.End).padding(horizontal = 3.dp).heightIn(min = 48.dp),
            shape = RoundedCornerShape(18.dp),
        ) {
            Text(stringResource(R.string.preview_on_map), style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun RecentFavoritesHeader(
    filter: FavoritesFilter,
    onFilterChange: (FavoritesFilter) -> Unit,
    onViewAllFavorites: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val title = stringResource(R.string.recent_favorites)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (filter == FavoritesFilter.All) title else "$title · ${stringResource(filter.label())}",
            modifier = Modifier.weight(1f).padding(top = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            fontSize = 16.sp,
        )
        Box {
            IconButton(onClick = { expanded = true }, modifier = Modifier.size(48.dp)) {
                KestrelIcon(
                    Icons.Outlined.MoreHoriz,
                    contentDescription = stringResource(R.string.more_actions_for, stringResource(R.string.nav_favorites)),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                FavoritesFilter.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(stringResource(option.label())) },
                        modifier = Modifier.heightIn(min = 48.dp).semantics { selected = option == filter },
                        trailingIcon = {
                            if (option == filter) KestrelIcon(KestrelIcons.Confirm, contentDescription = null)
                        },
                        onClick = {
                            expanded = false
                            onFilterChange(option)
                        },
                    )
                }
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.view_all_favorites)) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    onClick = {
                        expanded = false
                        onViewAllFavorites()
                    },
                )
            }
        }
    }
}

@Composable
private fun TargetField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    search: Boolean = false,
    errorMessage: String? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val requester = remember { BringIntoViewRequester() }
    if (focused) {
        LaunchedEffect(WindowInsets.ime.getBottom(LocalDensity.current)) {
            requester.bringIntoView()
        }
    }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (search) 18.dp else 14.dp)
    val outline =
        when {
            errorMessage != null -> colors.error
            focused -> colors.mapPreviewAccent
            else -> Color.Transparent
        }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        modifier =
            Modifier
                .padding(horizontal = 3.dp)
                .fillMaxWidth()
                .bringIntoViewRequester(requester)
                .onFocusChanged { focused = it.isFocused }
                .semantics {
                    contentDescription = label
                    if (errorMessage != null) error(errorMessage)
                }.background(colors.surfaceContainerLow, shape)
                .border(2.dp, outline, shape),
        decorationBox = { field ->
            Row(
                modifier = Modifier.heightIn(min = if (search) 49.dp else 51.dp).padding(start = 16.dp, end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (search) KestrelIcon(KestrelIcons.Search, null, tint = colors.onSurfaceVariant, size = 20.dp)
                Box(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
                    if (search && value.isEmpty()) {
                        Text(label, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    field()
                }
                if (search && value.isNotEmpty()) {
                    IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(48.dp)) {
                        KestrelIcon(KestrelIcons.Dismiss, stringResource(R.string.clear_search), size = 18.dp)
                    }
                }
            }
        },
    )
}

@Composable
private fun GoToFavoriteRow(
    item: LibraryEntry,
    renderer: ThumbnailRenderer?,
    preview: RoutePreview?,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val summary =
        when (item.kind) {
            LibraryItemKind.Place -> {
                stringResource(R.string.favorites_place_summary, item.description(context))
            }

            LibraryItemKind.Route -> {
                val meters = remember(item, preview) { item.previewDistance(preview) }
                stringResource(R.string.route_summary, meters?.let { mapPreviewDistance(it) } ?: "—")
            }
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.preview_on_map), onClick = onClick)
                .padding(horizontal = 3.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (renderer != null) {
            MapThumbnail(
                points = remember(item, preview) { item.thumbnailPoints(preview) },
                renderer = renderer,
                modifier = Modifier.size(width = 60.dp, height = 58.dp).clip(RoundedCornerShape(18.dp)),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(item.name, style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, lineHeight = 22.sp)
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        KestrelIcon(Icons.AutoMirrored.Outlined.NavigateNext, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp)
    }
}

@Composable
internal fun mapPreviewDistance(points: List<LatLng>): String = mapPreviewDistance(remember(points) { favoriteDistanceMeters(points) })

@Composable
private fun mapPreviewDistance(meters: Double): String {
    val context = LocalContext.current
    return if (meters >= 1000.0) {
        stringResource(R.string.display_kilometers, context.displayNumber(meters / 1000.0, 2))
    } else {
        stringResource(R.string.display_meters, context.displayNumber(meters, 0))
    }
}
