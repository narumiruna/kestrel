# Kestrel guidelines

- These rules apply to the entire repository; if rules conflict, follow the `AGENTS.md` closest to the target file.

## Documentation

- Treat current code and configuration as the source of truth for implementation details.
- Keep only verified, reusable project guidance here, not task history, speculation, or secrets.
- For files in `web/public/docs/`, edit only the originals in `docs/`, then follow the [publishing instructions](web/README.md#public-api-documentation) to rebuild and verify the copies.

## Android and UI

- Use Spotless and ktlint for Kotlin, keep trailing commas, and follow the [Detekt configuration](detekt.yml).
- Declare new DataStore fields as nullable with a default value (for example, `T? = null`).
  - Read with `ignoreUnknownKeys = true` and write with `encodePreservingUnknown` to preserve unknown fields.
  - Carry unknown fields across list updates only when the entries have matching stable IDs.
- Identify places, routes, and library items by stable IDs such as `libraryItemId`; `name` is for display only and need not be unique.
- In Compose, collect `LocationService.runtimeState` to determine the mock location state instead of inferring it from `remember`.
- Replace an active mock directly with `setLocation()` or `startRoute()`.
  - Do not call `LocationService.stop()` first, as this can cause a race between foreground service start IDs.
- Keep `MainActivity` in `singleTask` mode so external map links open in Kestrel's task.
- Ensure `RouteGenerator` produces the same route for the same parameters and random seed.
- In Backend mappers, sort stored waypoints by `sequence` rather than trusting the array order.
- Use only MapLibre for Android and Web maps.
  - On the Web, do not resize markers with global `button` styles or override marker placement with `position`.
  - In `RouteMapEditor`, update the route when its source exists or the style is ready; otherwise wait for `style.load`, not another `load`.
- Prefer a consistent sans-serif typeface for English and CJK text on the Web.
- Make the primary task and next step obvious, and reveal secondary actions as needed through clearly labeled, easy-to-find controls.
- Check the existing workflow before adding buttons, navigation, or modes to avoid duplicate features and unnecessary clicks.

## Development commands

- Run `just --list` at the repository root and prefer existing recipes.
- Use JDK 26 for Android and Gradle, and Node.js 22 for Backend and Web.
  - Run `npm ci` at the repository root when first setting up Backend or Web and whenever `package-lock.json` changes.
  - Use `node_modules/.bin/biome` from the repository root for Web checks because `npm exec -- biome` can install an unrelated package.
- `just build` builds Android only.
- `just format`, `just check`, and `just lint` cover only Android and Web; use `just backend-format` to format Backend code.

## Permissions and limits

- For questions, reviews, diagnosis, or planning, inspect and report only.
- When the user requests edits or builds, limit work to in-scope local changes and non-destructive checks.
- Do not manually edit `node_modules/`, third-party code, build outputs, or generated files.
- Limit each command or tool call to 180 seconds and split longer work into steps you can monitor and stop.
- Get explicit user approval before any of the following actions:
  - Writing to external systems (including pushes, merges, releases, and deployments) or performing any operation in production.
    - Merging a Release PR triggers production deployment and APK publication.
  - Deleting or overwriting data or modifying a database.
    - Both `just cloud-up` and `just webtest-up` run migrations and seed their databases.
  - Changing the state of a physical device, including with `just br`, `just install`, or `just run`.
    - Confirm the target device and purpose first.
  - Running `just reset`, `pm clear`, connected instrumentation tests, or any workflow that uninstalls or might reinstall the app.
    - First warn the user that these actions can erase favorites, preferences, and mock location state.
    - If the data must be preserved, back up DataStore (including `files/datastore/kestrel_prefs.preferences_pb`) with `adb shell run-as` before proceeding.
    - Never use `just reset` for smoke-test setup or rely on automatic restore.
- The user must select Kestrel as the mock location app in Android Developer options.
- Do not bypass Play Integrity or SafetyNet or claim that Kestrel can evade detection.
- Do not implement track recording or GPX/KML import or export.

## Security and databases

- Preserve the existing rules for safe retries, idempotency, revocation, and expiration across authentication, sessions, refresh tokens, TOTP, sync, and remote commands.
  - Persist `refreshRequestId` before refreshing and reuse it only for retries of the same rotation.
  - Preserve consumed-token history and use compare-and-set against the observed rotation when recovering the encrypted successor.
  - On Android, bootstrap sync if the current user has no matching cursor or synced content lacks library items.
- Keep the new-password minimum length off the Web sign-in form and out of step-up authentication.
- Never include `Authorization` headers, request bodies, query strings, passwords, refresh tokens, TOTP codes, location data, or other secrets in [logs](docs/operations.md#what-may-be-logged).
- When changing `backend/prisma/schema.prisma`, add a reviewable migration without rewriting existing migrations, then run `just backend-check` to regenerate Prisma Client and verify the changes.
- Prisma does not roll back automatically; verify backups and follow the [recovery procedure](docs/operations.md#migration-rollback-and-recovery) before running migrations, restores, or `prisma migrate resolve` in production.
- Deploy to production with `compose.yaml` only; keep source bind mounts and hot reload in `compose.dev.yaml`.
- Read `KESTREL_API_BASE_URL` in the Web proxy at runtime, not in a Next.js build-time rewrite.
- Keep the release keystore outside the repository and set all four `KESTREL_RELEASE_*` environment variables for Android releases.
  - Never weaken the [signing checks](docs/operations.md#android-release-signing) or publish an unsigned APK.

## Testing and verification

- Choose `just android-verify`, `just backend-check`, `just web-verify`, and `just i18n-check` according to the scope of the change.
- Before pushing, run all [applicable CI checks](.github/workflows/ci.yml) for every affected workspace.
- Put pure Kotlin tests in `app/src/test/` and tests that require an Android `Context` in `app/src/androidTest/`.
- For small Android changes, you can start with `./gradlew :app:testDebugUnitTest --tests '<fully-qualified-test-class-name>'`, but you must still run `just android-test` before finishing.
- Verify browser behavior and appearance with Chrome DevTools, not Playwright.
  - During the Web proof of concept, check only 1440×900 in light mode unless the user requests other views.
  - In login smoke tests, check `location.pathname === '/login'` before filling or submitting the form to avoid editing a saved place or route after a redirect.
- Store all verification screenshots outside the repository.
- Give one manual smoke-test step at a time unless the user asks for the full checklist.
- For approved remote-control smoke tests, use separate Android and Web sessions for the same disposable account.
  - Pass the intended `baseUrl` explicitly to `RemoteControlDeviceSmokeTest` because it defaults to production.

## Git and releases

- Stage only the intended paths and never use `git add -A` or `--no-verify`.
- Never stage or commit images (including baselines and snapshots), other binary files, or `*.tsbuildinfo` caches.
  - If a binary image appears in the staged diff, immediately unstage it and stop the commit.
- Use Conventional Commits and omit `Co-Authored-By` and other agent attribution unless the user explicitly requests it.
- Include one [`.changenote/*.md`](.changenote/README.md) file in the same PR for each independent change that affects a release.
  - Describe the user impact and specify `patch`, `minor`, or `major` for `kestrel`.
- If a change does not affect a release, do not run any `changenote` commands or add empty or placeholder notes.
- When preparing a release of existing changes, run the Changenote `doctor` and `status` commands in the [release procedure](docs/operations.md#prepare-a-release) even if no new note is needed.
