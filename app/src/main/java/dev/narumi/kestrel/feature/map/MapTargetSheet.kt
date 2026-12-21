package dev.narumi.kestrel.feature.map

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.FavoritesSortMode
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.description
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.parseCoordInput
import dev.narumi.kestrel.feature.favorites.FavoritesFilter
import dev.narumi.kestrel.feature.favorites.label
import dev.narumi.kestrel.feature.favorites.visibleFavorites
import dev.narumi.kestrel.ui.components.KestrelIcon
import dev.narumi.kestrel.ui.components.KestrelIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoToSheet(
    sheetState: SheetState,
    items: List<LibraryItemWithContent>,
    itemsLoading: Boolean,
    onApplyPoint: (LatLng) -> Unit,
    onApplyItem: (LibraryItemWithContent) -> Unit,
    onViewAllFavorites: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        MapTargetContent(items, itemsLoading, onApplyPoint, onApplyItem, onViewAllFavorites)
    }
}

@Composable
internal fun MapTargetContent(
    items: List<LibraryItemWithContent>,
    itemsLoading: Boolean,
    onApplyPoint: (LatLng) -> Unit,
    onApplyItem: (LibraryItemWithContent) -> Unit,
    onViewAllFavorites: () -> Unit,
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

    LazyColumn(
        modifier = Modifier.fillMaxWidth().imePadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(stringResource(R.string.choose_location_or_route), style = MaterialTheme.typography.titleLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChipChoice(stringResource(R.string.nav_favorites), !showCoordinates, true) { showCoordinates = false }
                ChipChoice(stringResource(R.string.coordinates), showCoordinates, true) { showCoordinates = true }
            }
        }
        if (showCoordinates) {
            item {
                CoordinatePreview(input, onInputChange = { input = it }, onApplyPoint = onApplyPoint)
            }
        } else {
            item {
                FavoriteSearch(query, filter, onQueryChange = { query = it }, onFilterChange = { filter = it })
                TextButton(onClick = onViewAllFavorites, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.view_all_favorites))
                }
            }
            when {
                itemsLoading -> {
                    item { Text(stringResource(R.string.loading_favorites)) }
                }

                items.isEmpty() -> {
                    item { Text(stringResource(R.string.no_favorites_yet)) }
                }

                favorites.isEmpty() -> {
                    item { Text(stringResource(R.string.no_matching_favorites)) }
                }

                else -> {
                    items(favorites, key = { it.item.id }) { favorite ->
                        GoToFavoriteRow(favorite, onClick = { onApplyItem(favorite) })
                    }
                }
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
    val showInvalid = input.isNotBlank() && parsed == null
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = input,
            onValueChange = onInputChange,
            label = { Text(stringResource(R.string.coordinates_or_maps_url)) },
            supportingText = {
                Text(stringResource(if (showInvalid) R.string.enter_valid_latitude_and_longitude_values else R.string.coordinate_decimal_hint))
            },
            isError = showInvalid,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { parsed?.let(onApplyPoint) },
            enabled = parsed != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.preview_on_map))
        }
    }
}

@Composable
private fun FavoriteSearch(
    query: String,
    filter: FavoritesFilter,
    onQueryChange: (String) -> Unit,
    onFilterChange: (FavoritesFilter) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        label = { Text(stringResource(R.string.search_favorites)) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    KestrelIcon(KestrelIcons.Dismiss, stringResource(R.string.clear_search))
                }
            }
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FavoritesFilter.entries.forEach { option ->
            ChipChoice(stringResource(option.label()), filter == option, true) { onFilterChange(option) }
        }
    }
}

@Composable
private fun GoToFavoriteRow(
    item: LibraryItemWithContent,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.preview_on_map), onClick = onClick)
                .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KestrelIcon(KestrelIcons.FavoriteFilled, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(item.name, style = MaterialTheme.typography.titleMedium)
            Text(
                text = item.description(context),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
