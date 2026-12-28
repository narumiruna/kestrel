# Changelog

## 0.12.4

### Patch Changes

- Keep the Favorites scroll position while the list reloads after returning from another tab.

- Reduce memory use in Favorites and the map target chooser by loading route geometry only for visible rows and selected items. A pending preview no longer takes you back to the map after you leave Favorites.

- Fixed a blank map on Android after returning from the Home screen. Kestrel still releases the map while in the background.

- Use OpenGL ES for Android maps to reduce graphics memory use without lowering map detail.

- Reduce the size and startup memory footprint of Android release builds by removing unused code and resources.

## 0.12.3

### Patch Changes

- Android releases the map in the background and restores the view when you return. To reduce memory use with large Favorites libraries, Kestrel fetches only the names it needs for the map and player, and reuses a renderer when map thumbnails are on.

## 0.12.2

### Patch Changes

- Android now leaves map thumbnails off by default to reduce memory pressure when scrolling through Favorites. To restore thumbnails in Favorites, the target chooser, and replacement comparisons, turn on **Settings → Map and startup → Map thumbnails**.

## 0.12.1

### Patch Changes

- Kestrel now uses a colorful falcon icon on the Android home screen, in browser tabs and in the Web app. Android themed icons, notifications and toolbar marks use a matching single-color silhouette.

## 0.12.0

### Minor Changes

- Open Web account settings in one click from the map. The workspace rail stays in place while you switch between Preferences, AI assistant and Security. Preview light and dark themes, return to your map panel, or sign out beside your username at the bottom of the settings sidebar.

- Search and manage Places and Routes without leaving the Web map. Add saved Places directly to a route, switch between Library and Editor, and keep editing or saving with the side panel closed. Back and Forward restore the filter in a Library link. Saving an item retries its list if the first load did not finish successfully.

### Patch Changes

- Focus the name when creating a Web draft. Keep keyboard shortcuts out of dialogs and return focus to the control that opened coordinate entry.

- Fix dragging a saved Place, keep the map zoom stable when panels move, and show a dynamic scale without covering map attribution.

## 0.11.0

### Minor Changes

- Browse thumbnail rows by type, search on demand, and tap a Favorite to preview it without starting playback. Management actions are in the row menu.

- Choose saved targets and coordinates separately, open route settings from a summary, and compare both maps before replacing a mock.

- Keep the map first and control an active mock from a bottom mini player in Favorites and Settings, with updated blue colors in light and dark themes.

- Find seven settings by task and review their effects in sheets. See startup behavior per Favorite, try editable random-route presets, and check sync and remote control separately.

### Patch Changes

- See more of the map before starting a route. The preview groups the route name, distance, and estimated time, and puts the round Play button beside speed and mode. Open Preview settings to check the waypoint count.

- After rotating the map, tap the compass to reset north without opening the target picker.

- Start from a map preview, identify saved targets by their thumbnails, and find filters beside the Favorites count. Settings show current values and let you type a recovery interval. During playback, see route progress on the map and the saved name across tabs.

- Adjust the speed and mode of a playing or paused route without closing its replacement preview. The preview keeps its own settings.

- Match the primary action colors in Kestrel Web to Android in both light and dark mode.

## 0.10.0

[Read the Kestrel 0.10.0 release notes on GitHub.](https://github.com/narumiruna/kestrel/releases/tag/v0.10.0)
