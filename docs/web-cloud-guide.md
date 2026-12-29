# Kestrel Cloud route editing

The map stays open while you work. Select **Library** or **Editor** on the left. Select the same tool again to hide the panel. The bottom bar shows the current item and its save status. Hiding the panel does not stop point addition or change the map zoom.

- In **Library**, choose a name to open the item, or **…** for details, sharing, or deletion. Opening another item can discard a draft. Choose **Keep editing** to cancel.
- Switching from **Editor** back to **Library** restores the search, filter, sort order, and list position.
- Use **New** for a Place or Route. Refresh and account controls are at the bottom left.

Outside a text field or dialog, press `/` to search or `?` to see the keyboard shortcuts.

## Account settings

Select **Account** at the bottom left to open settings. If a draft is unsaved, choose **Keep editing** to stay on the map or **Discard changes** to continue.

Select **×** or **Account** again to return to the previous map panel. If you used **Focus map**, **Show panels** reopens the last tool. To open a different panel, follow the **Library** or **Editor** link. If the item no longer exists, Library opens without selecting a replacement.

When you link a sign-in provider or authorize OpenRouter in the same tab, Kestrel can restore the map selection, filter and panel. It does not add this information to the authorization request.

To end the current session, select **Sign out** beside your username at the bottom of the settings sidebar, then confirm.

## Sign in to Android with a QR code

You can create a code only if the server enables Android QR login and your Web session was created within the previous ten minutes. If prompted, sign in again through the normal login page. If QR login or Google Play services is unavailable, use your password and an authenticator or recovery code, or OIDC if enabled.

Open **Account → Security → Sign in with a QR code** and choose **Create Android login code**. The code lasts five minutes. Do not send a QR screenshot to another person: it is a short-lived bearer capability even though it contains no password or session token.

Scan the code from the signed-out Android app. Only the same active Web session that created the attempt can approve or cancel it. Before approving, compare the username, server, Android device label, and six-digit matching code on both screens. Cancel or create a new code if the device is unexpected, any displayed value differs, or another device claimed the code. The completed Android session appears under **Active sessions** and can be revoked independently. QR login starts cloud sync but does not enable Web remote control.

## Create or edit a route

Choose **New → New route**, or open a route in **Library** and select **Editor**.

A route draft follows one task sequence:

1. **View** — inspect the route without adding or dragging points.
2. **Edit** — add, select, and manage the ordered waypoints shown on the map.
3. **Playback** — preview the route, choose a positive, finite default speed, and decide whether to stop at the end, repeat from the start, or travel back and forth.
4. Save manually, then play the intended snapshot on Android or share the saved revision.

Switching tabs preserves the draft and Undo/Redo history. Use the bottom bar to save. Open **Route details** for the description and visibility setting.

The map is a live preview of the draft. Kestrel does not auto-save routes.

## Add and edit waypoints

Routes require 2–1000 waypoints. Latitude must be from −90 to 90 and longitude from −180 to 180.

You can build the same path with pointer, touch, or keyboard:

- In **Edit**, choose **Add on map** in the bottom bar and click the map to append points. Press Escape to stop adding.
- Open **Library** and choose **Add** beside a saved Place to append it without leaving the route. Choosing its name opens the Place instead.
- Choose **Enter coordinates…** to add a point by latitude and longitude. You can also set its speed and pause duration.
- Drag a numbered map marker to move it.
- Select a marker or a row in **Waypoints**. At low zoom, some marker labels are hidden. Use the list to select a point precisely.
- Open **Waypoints** to reorder, duplicate, edit, or remove a point.

### Undo and Redo

**Undo** and **Redo** cover only path changes made during the current draft. Discarding the draft, selecting another route, starting another draft, or reloading the page clears the history.

### Reverse route

**More → Reverse route** changes `A → B → C` into `C → B → A`. It changes direction but normally keeps the same geometry and distance. Associated waypoint metadata stays with each point.

### Close loop

For a route that repeats from the start, use **Close loop** in **Edit** if the endpoints differ:

```text
A → B → C becomes A → B → C → A
```

This adds a visible return segment instead of letting playback jump directly from the old endpoint to the start. You do not need this step when traveling back along the same path.

## Suggest a path from a screenshot

Manual editing needs no AI setup. It connects ordered waypoints with direct segments, not road snapping. Moving or removing points can cut corners, including after an assistant proposal.

In **Account → AI assistant**, connect your provider and save an image-capable **chat** model and thinking setting. Kestrel does not substitute another model.

1. In **Editor → Edit**, choose **Suggest a path**.
2. Describe a visible path change (up to 2000 characters). Optionally enter a loop target from **0.1 to 20 km**.
3. Choose **Capture map**. Review the exact PNG, capture time, dimensions, source, and selected provider/model. Capture includes the map, visible route markers/labels/leaders, and attribution, not the whole page, inspector, account UI, Places, or device data.
4. Confirm image transfer, then choose **Generate path**. Opening the assistant, typing, and capture do not call the inference provider. Removing the image prevents submission; capture and confirm a new one. There is no image-free fallback.
5. Review the separate approximate candidate on the existing map. Check its point count, measured distance, source, and any loop error. Use **Apply path** once to replace only the path as one Undo step, or **Discard suggestion**. Confirm separately if event-bearing waypoints will be removed.
6. Apply does not save, share, sync, or send a device command. Retained and moved waypoints keep their speed and pause settings. New points have no speed or pause overrides. Use **Save route** when ready.

### Capture limits and source permission

- Capture waits at most **5 seconds**. Submit within **120 seconds** of capture. The submitted review image expires **10 minutes after capture**.
- Camera, map size, style, or draft changes before submission require explicit recapture. After submission, camera-only panning does not change the frozen image or its coordinate conversion.
- Upload authentication and reception have a **15-second** deadline. A timeout or busy service leaves the draft unchanged; capture and submit again explicitly. Requests are not replayed automatically.
- One PNG is required: at most **2 MiB** and **1600 pixels per side**. A loading, blank, incomplete, CORS-blocked, or unavailable map is not a valid capture.
- Only OSM-based **plain**, **dark**, and **terrain** styles support capture; terrain is a color treatment, not elevation. Esri satellite capture is disabled pending source-owner permission. Manual satellite editing remains available. See [source terms and official evidence](route-assistant-source-terms.md).
- Capture supports flat **Mercator at zero pitch**. Unsupported views or repeated worlds require manual view adjustment, not an automatic camera reset.

### Accuracy, privacy, and recovery

Every result is an **approximate visual path**, not verified roads, geocoding, or navigation. Only the confirmed screenshot supplies new-path evidence. There is no road graph, external search, routing service, geographic-memory lookup, Places lookup, or inferred off-screen connection. Identify ambiguous visible targets, adjust the map manually, and recapture when needed. Crossings, access, direction, barriers, and safety cannot be verified from the image.

Distance is measured from the final direct-segment path. Loop proposals must stay within **±10%** of the target and close within **10 m**, with at most **3 candidate attempts**. Excessive or invalid geometry fails; it is not truncated or silently simplified. Preview, Apply, Save, sync, and playback use the same geometry. Redistribution must retain applicable source credit and licensing obligations.

The image and request can reveal precise positions. Your provider can charge for image input and retain data under its own account terms. Full draft coordinates and conversion metadata stay inside the authenticated application; the provider receives the image, bounded request, dimensions/map rectangle, visible marker references, and optional loop target. Local transient storage does not guarantee provider deletion or no training.

There is no automatic capture, submission, retry, or chat/image persistence. Reload or restart does not recover the conversation. Only a manual Save persists the approved route geometry.

**Stop** aborts local work and requests cancellation. Stream loss or disconnect does not prove that upstream inference stopped, prevent charges, or guarantee a refund. After failure, review the state and explicitly capture/submit again; paid requests are not replayed automatically.

Capture again if you edit the draft (even if you Undo), switch routes, discard, save successfully, change AI settings or credentials, or sign out. Wait for Save or credential refresh to finish before applying a suggestion. An invalid assistant loop target does not block manual Save. Avoid editing the same route in multiple tabs: one save can overwrite another.

See the [API contract](route-assistant-api.md) and [operations requirements](operations.md#route-assistant-operations).

## Draft, Share, and Android device behavior

These actions intentionally use different snapshots:

- **Save route** writes the current draft as the next cloud revision.
- **Share saved revision** exposes the latest successfully saved revision, not unsaved changes.
- In **Playback**, choose **Play current draft on device** to preview the unsaved route command, or **Play saved route on device** for a clean route. Check the target device and whether the command will replace an active mock before sending.

The **Mark route as public** compatibility flag does not create a public link. Use **Share** after saving to create, copy, disable, or re-enable the actual public link.

### Share link checks

Share checks the saved item's link status before enabling link creation or changes. **Checking link status…** is not a claim that no link exists. If the check fails, **Retry** reads the status again; it does not create or change a link. A failed Create or link change also requires this read before another write.

### Device command status

After sending a command, the dialog retains its command reference and last confirmed status. **Refresh status** reads the device response; it does not send another command. A matching Applied, Failed, or Expired result completes that operation. An unrelated or missing latest command does not confirm its result.

If the result cannot be confirmed, the command may still run. The send controls stay unavailable for that unresolved operation. If submission itself has no confirmed result, check Android; do not assume that the request failed or repeat it automatically.

A confirmed API rejection, such as a device conflict, is different from an unknown result. Check the error and device status. You can select another device or send a new command when the selected device is ready.

**Close** or Escape closes the Device dialog without cancelling the command. Reopening the same Device action restores pending tracking, including a submission whose response has not arrived. Switching Route tabs also preserves that tracking. Reloading or leaving the current editor can end local tracking; these actions do not cancel a command already sent. Check Android before starting another operation after local tracking ends. Stop does not guarantee immediate cancellation.

## Cancellation and recovery

- Closing an unsubmitted coordinate, Share, Device, or delete dialog does not submit its action. Closing after submission does not undo a completed or pending request.
- Internal navigation with unsaved work asks whether to keep editing or discard the draft.
- **Discard** restores the latest saved route and clears path history.
- A failed Save keeps the draft. Check the error near Save.
- If Places fail to load, you can still edit a route. If the list fails to reload after a save, the saved item stays visible. Use **Try again** in **Library** to reload the data.
- **Map unavailable** — continue editing with saved places, exact coordinates, or **Waypoints**.
- **Route preview unavailable** — the basemap loaded but the route preview failed. Continue editing in the panel or select **Retry map**.
