# Kestrel Android guide

Kestrel uses Android's official mock-location APIs. Before starting a mock, enable Developer Options, select **Kestrel** as the mock-location app, and grant the permissions requested on Map.

## Preview and start a point

1. Open **Map**.
2. Tap the map or tap **Choose a preview target**. You can also tap the search bar at the top of the map. The sheet opens on **Favorites**. Search by name or use the three-dot menu to filter by type. Tap a row to preview it. For a coordinate pair or supported Maps URL, switch to **Coordinates** and choose **Preview on map**. You can switch sources without losing the input while the sheet is open.
3. Check the blue preview marker and coordinates before you start.
4. Choose **Mock this point**.

A preview does not change the system location. If another mock is active, choose **Compare and replace** to compare **Current** and **After replacement**. Check the coordinates or the route name, distance, speed, and mode. For unnamed routes or matching names, check the endpoints. If either target changes, review the updated comparison before confirming. The comparison works with or without map thumbnails.

- **Back** or the close button closes the comparison and keeps the preview.
- **Cancel preview** discards the draft. Neither action stops or resumes the current mock.
- Confirm **Replace current mock** to switch. Check the status or error message before you retry.

After you rotate the map, tap the compass beside the search bar to point the map north again.

When Kestrel goes into the background, it releases the map to save memory. This does not stop an active mock. When you return to the same screen, Kestrel restores the view. Map tiles can take a moment to reappear.

With no mock running, tap the heart (**Save point**) beside a new point to keep a point preview in Favorites without starting it. You can also hold any map location and choose **Save favorite**.

## Preview and play a route

- Tap multiple map locations to build a route, or tap the shuffle button (**Generate random route**).
- Random-route presets provide a starting point; custom point count and spacing remain available. **Preview route** draws the route but does not start playback.
- Check the route name, distance, and estimated travel time in the preview. These details share a line when space allows. Tap the speed and mode summary to open **Preview settings**. Check the waypoint count or change the draft speed and Once/Loop/Ping-pong mode. The changes do not edit a saved Favorite or change current playback. Close the sheet and tap the round **Play route** button next to the summary.
- During playback, the percentage shows your position along the route. It decreases on the return leg in Ping-pong mode. Tap the speed and mode summary to change the active route without restarting it. The selected values reflect the service response. A paused route stays paused. The speed choices include 5, 10, 15, and 20 km/h and the current speed.
- When you preview a replacement route, use the speed and mode summary under **Current** to change the playing or paused route. Use the summary under **Route preview** to change only the draft.
- The heart (**Save route**) keeps a new route preview in Favorites without starting it when no mock is running.
- **Undo last waypoint** stays directly available. On a phone, tap **×** to clear an idle preview or the shuffle button to replace it with a random route. On a wide screen, use **More preview actions** in the side panel. For a replacement preview, use **Cancel preview**. These actions do not affect active playback.
- While a route is active, Pause, Resume, and Stop remain available on Map, in the Android notification, and in the mini player below the content in Favorites and Settings. Tap the status or name to return to Map. For a single point, the player lets you return to Map or stop the mock.

If Kestrel cannot apply a point or route, it keeps the previous valid mock when Android permits and shows a corrective message. Recheck app permissions and **Developer Options → Select mock location app** before retrying.

## Favorites

**Favorites** shows saved points and routes in one scrolling list. Use the coordinates or route summary to distinguish items with the same name. [Map thumbnails](#map-thumbnails) are off by default.

Favorites and the map target chooser load route distances for visible rows. A dash appears while a distance is loading. Turning off thumbnails does not hide distances. Tap a row to load its latest saved details for the preview. If the item is no longer available, the current preview stays in place. If you leave Favorites before a row finishes loading, the result does not change your tab or preview.

- Choose **All / Places / Routes** first. Tap the magnifying glass (**Search Favorites**) to search names without matching case. Closing search clears the query, not the type filter.
- The number beside **Favorites** shows how many saved items match. **Clear search** removes only the text; **Clear search and filters** restores the full list when nothing matches.
- The sort button shows the current order (**Name** for alphabetical order). Open it to choose **Manual / Recent / Alphabetical**.
- The header and controls scroll with the list so items remain reachable on short screens and with large text.
- Tap anywhere on a row except its three-dot menu to preview the item on Map without starting or replacing a mock. Open the menu to edit, rename, move, or delete without previewing.
- Point and route edits are saved only after **Save** succeeds. **Cancel** makes no stored change.
- Choose **Manual** to move an item relative to the previous or next visible result. Clear search and filters to see the full order.
- Delete requires confirmation. Deleting a synced point also removes it through cloud sync. Deleting a saved route removes the local route, not its cloud copy. Deleting the Favorite selected for app opening returns that setting to the last map view.

Favorite names do not have to be unique; Kestrel identifies saved items independently of their display names.

## Settings

Each row shows the current value or status. Tap **Map thumbnails** to switch it on or off. Other rows open a sheet with the available actions.

| Group | Settings |
| --- | --- |
| Map and startup | When app opens, Map links, Map thumbnails |
| Route playback | Random routes, Route recovery |
| Preferences and connections | Language, Cloud sync, Web remote control |

For startup, random routes, and recovery, choose **Save changes** to apply your draft. Closing the sheet without saving discards edits. Language selection and actions such as sign-in have their own immediate effects.

### When app opens

- **Last map view** returns to the map area last viewed.
- **Current device location** centers the map after a location fix is available.
- **A Favorite** preserves the existing type-specific behavior:
  - a saved point starts mocking after launch;
  - a saved route opens as a preview and does not start playback.

Choosing **A Favorite** never silently selects the first item; select an item and save explicitly.

### Map links

Kestrel supports `geo:` coordinate links and Google Maps links containing coordinates. Android controls which app opens a link. Testing a link creates a preview and does not stop active playback.

### Map thumbnails

**Settings → Map and startup → Map thumbnails** is off by default to reduce memory use when scrolling. The switch saves your choice on this device. It controls the small maps in Favorites, the target chooser, and replacement comparisons. It does not affect the main map or the ability to preview a Favorite.

When thumbnails are on, each list or comparison draws them one at a time. MapLibre can request [OpenStreetMap](https://www.openstreetmap.org/copyright) tiles for visible items. Tile requests can reveal the map area to the tile provider, even when cloud sync is off.

### Random routes

Choose **Short** (10 points, 20 m apart), **Local** (20 points, 50 m apart), or **Long** (100 points, 500 m apart). Adjust the draft from 2 to 1,000 points and 1 to 10,000 m. There is one fewer segment than points: **Local** estimates 19 × 50 m = 950 m.

The generator uses its last-used values first. Saving new defaults does not override them. To clear last-used values and restore the defaults, choose **Use recommended**, then **Save changes**.

### Route recovery

Route recovery controls how often active progress is saved:

- **1 s** saves most often and limits replay to about one second.
- **5 s** is the default.
- **15 s** writes less often but can replay more of a route.
- To use a different interval, enter a whole number from 1 to 60 in **Custom interval** and choose **Save changes**.

The choice applies to the next route start or restore. A route restored after process death resumes unpaused.

### Language

Select a language to apply it on this device. The app reloads the interface. No account is required.

### Cloud sync

Cloud sync and Web remote control have separate status rows. A successful sync does not allow remote commands.

Sign in with username, password, and then an authenticator or recovery code. When the selected server enables OIDC, **Continue with _provider name_** opens the system browser for authentication and returns to Kestrel through its verified Android App Link. Kestrel keeps the callback ticket and client nonce in app-private storage until exchange succeeds or the server definitively rejects it, so an ambiguous network failure can resume when Settings reloads. Local Favorites remain available while signed out or offline. Sync errors retain the previous local data and provide a retry/reconnect action.

When the server enables **Sign in from Kestrel Web**, a signed-out Android app can also use a five-minute QR code:

1. On Kestrel Web, open **Account → Security → Sign in with a QR code** and explicitly create a code. If Web asks for recent authentication, sign in again normally first.
2. In Android **Settings → Cloud sync**, choose **Scan Web login QR code**. Google Code Scanner may download its scanner module. Kestrel itself does not request camera permission.
3. Compare the server, username, Android device label, and matching code on both screens. Cancel if any value differs.
4. Confirm on Android, then approve from the same Web session that created the code. Android waits for approval, stores its new independent session encrypted, and starts sync.

The QR action requires Google Play services. If scanning is unavailable or its module cannot download, use password/TOTP/recovery-code or OIDC sign-in instead. An expired, denied, or competing claim requires a new QR code. Pending QR state is app-private and excluded from backup so an ambiguous response can retry after process restart. QR login never enables Web remote control; that remains a separate opt-in.

OIDC account provisioning and collision behavior are documented in [OIDC sign-in](oidc.md). The QR protocol and threat boundaries are documented in [Android QR login API](android-qr-login-api.md) and [device and session security](device-session-security.md).

The server address can be changed only while signed out so account, session, and remote-control state cannot be split between servers.

When a point differs on this device and in cloud sync, Kestrel previews both versions before you confirm one of these outcomes:

- **Keep this device** — upload this device's version.
- **Keep cloud version** — replace this device's copy.
- **Keep both** — preserve both as separate Favorites.

### Web remote control

Web remote control is opt-in and requires cloud sign-in. Enabling it asks for confirmation and explains that the Web dashboard can replace or stop this device's mock while Kestrel is open or its mock service is running.

Disabling remote control applies immediately after the server confirms the opt-out. If Kestrel cannot authenticate or reach the server, the switch remains on and Settings asks you to reconnect and retry. Signing out while remote control is enabled first disables it; if that opt-out fails, Kestrel keeps the account signed in so you can recover safely. Android or the backend cannot recall a command already delivered to the device; see [device and session security](device-session-security.md) for the exact boundary.

## Navigation and accessibility

- Back closes the current dialog, sheet, or search field before returning from Favorites or Settings to Map.
- Map gestures have labeled coordinate, Favorite, generator, undo, and clear alternatives.
- Controls support touch, D-pad/hardware keyboard activation, TalkBack state announcements, large text, dark mode, compact phones, landscape, and wider layouts.
