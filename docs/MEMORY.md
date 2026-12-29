## GOTCHA

### Build and tooling

- Symptom: Web-only `just` recipes fail before running because `JAVA_HOME` is unset. Cause: a top-level `env_var("JAVA_HOME")` is evaluated for every recipe. Fix: use a Java 26 `env_var_or_default` at the top level and let Android recipes consume it.
- Without a workspace install, `npm exec -- biome` can install the unrelated `biome@0.3.3`. Use `npm ci` at the repository root and the locked `node_modules/.bin/biome` from `@biomejs/biome` for Web checks.
- Symptom: Detekt rejects JVM target 26. Cause: Detekt 1.23.8 only accepts targets through 22. Fix: use Detekt 2.0.0-alpha.5+ with the `dev.detekt` plugin ID and migrate renamed config/report keys and baseline IDs.
- Next.js 16.2 requires the TypeScript 6 JavaScript API and does not recognize TypeScript 7 alone. Keep TypeScript 7 aliased as `@typescript/native` for the `tsc` binary and alias `typescript` to `@typescript/typescript6` until Next.js supports the TypeScript 7 CLI/API directly.
- If TypeScript cannot see new Prisma models after a schema edit, run `cd backend && npm run prisma:generate` before checking types or building.
- Backend `dist/` may contain root-owned files from prior Docker/dev runs; `npm run build` / incremental typecheck can fail with EACCES unlink/open errors until ownership is fixed or incremental output is avoided.
- Do not stage Web `*.tsbuildinfo` caches after type checks or builds.

### Web map and route display

- If Web route markers stretch or shift vertically, check for global `button` sizing leaking into `.route-marker`. Keep `button.route-marker { min-height: 0; }` and a hit target larger than the dot.
- If markers drift farther from the route line with each waypoint, check for `button.route-marker { position: relative; }`. It overrides MapLibre’s `.maplibregl-marker { position: absolute; }`, putting buttons in inline layout before MapLibre transforms them. Let MapLibre set `position`; do not set it on `button.route-marker`.
- If the route summary updates but the line and markers stay stale until the next interaction, check when the route source syncs. While tiles load, `isStyleLoaded()` can return false even after the initial `load` event. Sync immediately if the source exists. Otherwise, wait for `style.load`, not another `load`.
- If the route zigzags despite a plausible marker count and distance, check waypoint order. Stored route revision arrays can be out of order. Sort parsed waypoints by `sequence` before returning them from Backend mappers.

### Authentication and sync

- Symptom: Concurrent or response-lost refreshes can strand Web/Android sessions or let replay races revoke the winner. Cause: one-time token rotation was not idempotent across tabs, process death, and transport ambiguity. Fix: bind retries to a durable per-session `refreshRequestId`, retain the encrypted immediate successor plus consumed-token history, and CAS recovery against the observed rotation.
- Symptom: Dev `admin` / `admin` web login cannot submit. Cause: the login form reused the registration `minLength=12` password constraint, while backend dev login intentionally allows the weak admin password. Fix: keep min-length only on registration/TOTP setup fields, not on login.
- Compose autofill attempts on Options cloud login were worse with 1Password: semantics `ContentType` prevented even password fill, while legacy `AutofillTree` / `AutofillNode` only filled OTP. A safer workaround is not rendering the OTP field until username/password are filled, so 1Password first sees a credential-only form.
- Android cloud sync cursors are scoped to the signed-in backend user. If the saved cursor belongs to another user/backend and sync uses `/sync/changes` instead of bootstrap, the UI can show `Sync complete` with no Places/Routes imported.
- Android library UI only shows rows with `library_items`; synced cloud `places`/`routes` can exist locally but stay invisible if their matching library item was not imported. Sync repair should re-bootstrap when synced content is missing library items and consume embedded `place.libraryItem` / `route.libraryItem` payloads.

### Browser and device checks

- Browser login smoke scripts must confirm `location.pathname === '/login'` before filling/submitting. An already-authenticated profile redirects to Map; blindly editing the first inputs can rename/save the selected Place or Route.
- For Web visual review in this WSL/Pi setup, default Chrome DevTools may fail MapLibre WebGL (`BindToCurrentSequence failed`) and Next 16 Turbopack may panic `Next.js package not found`; use `next dev --webpack` plus a separate Chrome launched with SwiftShader flags (`--use-gl=angle --use-angle=swiftshader --enable-unsafe-swiftshader`).
- During manual smoke guidance, give exactly one next test step at a time. Do not dump a multi-step checklist unless the user explicitly asks for the full list.
- Before any command that could reinstall or uninstall the app, clear app data, or erase app-private state, explain the risk of losing favorites, preferences, and mock state. Examples include `connectedDebugAndroidTest`, `pm clear`, and similar install or instrumentation commands. On a primary device, do not suggest or run them unless the user has explicitly accepted the risk or backed up the data with `adb shell run-as`.
- `just reset` wipes favorites, preferences, and mock state. Do not rely on automatic restore. Never use it in smoke-test setup; run it only with explicit consent to lose data. To preserve preferences, back up `files/datastore/kestrel_prefs.preferences_pb` via `adb shell run-as` first.
- Get explicit approval for the physical Web smoke test `RemoteControlDeviceSmokeTest#webDashboardCommandsArePolledAppliedAndAcked`. Connected instrumentation temporarily replaces cloud and remote-control state. Use `node scripts/create-remote-web-smoke-session.mjs --out /private/tmp/kestrel-remote-web-physical-smoke.json` for the throwaway account. Pass the intended `baseUrl` explicitly with `remoteWebSmoke=true` and `sessionBase64`.
- Use separate Android and Web sessions for the same user in the physical smoke test. If they share a refresh token, a Web refresh can leave Android showing `Session expired. Please sign in again.`
- For that physical smoke test, grant runtime location and notification permissions and the `android:mock_location` app op before polling starts. Changing app ops during instrumentation can interrupt polling. Without runtime location permission, the location foreground service cannot start.
- For adb map-link smoke tests, some devices use `cmd package query-activities` instead of newer `query-intent-activities`; escape `&` in `am start -d` URLs or the remote shell truncates the intent data.

### Android runtime and storage

- Collect `LocationService.runtimeState` to decide whether a mock is active. Do not infer playback from local Compose `remember` values.
- Do not issue `LocationService.stop()` immediately before `setLocation()` / `startRoute()` to replace an active mock. The STOP can win the service start-id race, tear down the foreground service, and leave the following `startForegroundService()` to time out with `ForegroundServiceDidNotStartInTimeException`; prefer atomic replace actions and `stopSelfResult(startId)` for STOP handling.
- If `LOCATION_SERVICE_TICK_MILLIS` drops below 1 s, revisit the tick-count conversion for route recovery writes.
- `Json { ignoreUnknownKeys = true }` protects DataStore reads but not decode/copy/encode writes: ordinary encoding drops fields written by a newer app. Route known-field updates through `encodePreservingUnknown`, and only carry unknown list-element fields when stable command/device identity still matches.
- Android `ACTION_VIEW` activities using `singleTop` can open inside the caller app's task. For Kestrel map links, keep `MainActivity` as `singleTask` so external links bring/open Kestrel's own task.

### Release, deployment, and app links

- Android adaptive launcher icon layers are `108dp × 108dp`; keep important artwork inside the central `66dp × 66dp` safe zone (`x/y = 21..87`) and size the logo about `48..66dp`. Legacy launcher PNG sizes are mdpi 48, hdpi 72, xhdpi 96, xxhdpi 144, xxxhdpi 192 px.
- Keep the canonical Android release keystore outside the repository. Never weaken the signing guard to publish an unsigned APK.
- The auto-tag flow must push tags with `PAT_TOKEN`, not the default `GITHUB_TOKEN`, or the follow-up `push.tags` release workflow will not fire.
- Use `compose.yaml` for GitHub Actions deploys. Deploying the dev stack can leave root-owned `.next` / `dist` files on the host and serve development assets.
- Next rewrites in `next.config.ts` bake the backend URL at `next build`; deploy images built without `KESTREL_API_BASE_URL` proxy to `localhost:3300`. Use the runtime `/api/backend/[...path]` route proxy instead.
- Keep the release fingerprint in `web/public/.well-known/assetlinks.json` for shipped credential sharing and the debug fingerprint for local verification unless the debug association is intentionally retired.
- Robots path rules are prefix matches; `Disallow: /dashboard/` does not block the exact `/dashboard` URL. Use `Disallow: /dashboard`, `/api/backend`, and `/share` when blocking both the collection root and descendants.

## TASTE

- Use `@radix-ui/themes` as Kestrel Web’s single UI component system, with Radix Colors for palette tokens; do not mix in Base UI or another primitive library.
- Never add images or other binary files to Git changes, commits, or pull requests (for example PNG, JPG/JPEG, HEIF/HEIC, WebP, GIF, or screenshot artifacts); keep browser-validation captures outside Git.
- Use Chrome DevTools for browser validation; do not run Playwright.
- During the Kestrel Web PoC phase, validate only one presentation target: wide-screen desktop in light mode at 1440×900. Do not add mobile, tablet, dark-mode, compact, zoom, or RTL viewport matrices unless explicitly requested.
- Keep every individual command or tool execution within 3 minutes; split longer work into observable, interruptible steps with timeouts of at most 180 seconds.
- For small Android code changes, run the narrowest relevant JVM test with `./gradlew :app:testDebugUnitTest --tests '<fully-qualified-test>'` during iteration; run `just android-test` before completion.
- Prefer `aria2c` for required large downloads (`brew install aria2` if unavailable), verify published checksums when provided, inspect size and transfer rate early, and abort when the ETA is unreasonable. Prefer existing workflow/signature evidence or a small metadata request when it already proves the requirement.
- Prefer a consistent sans-serif UI typeface for Kestrel Web; avoid decorative serif display fonts that make English/CJK hierarchy feel mismatched.
- Prefer progressive disclosure in UI/UX: keep each screen focused on its primary task, preserve secondary/advanced functionality in clear contextual locations, and avoid redundant CTAs or extra mode-switch clicks.
- When reviewing or closing plan docs, do not move unfinished items into backlog/other plans just to make the current plan archivable unless the user explicitly asks for that re-scoping.
- Keep local Docker Compose optimized for live reload, but keep deploy Compose production-only: no source bind mounts, built images, `next start`, and backend `start:prod` after Prisma migrations.
