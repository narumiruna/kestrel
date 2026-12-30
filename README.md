# 🦅 Kestrel

Kestrel is an Android app that sets your device's location to anywhere in the world — no root required.

Pin a single point, walk a route at a speed you choose, or let Kestrel generate a random walking path.
It uses Android's official mock-location APIs, so it works on a normal, unmodified phone.

- 📍 **Mock a point** — tap the map, paste `lat,lng`, or paste a Google Maps link.
- 🚶 **Play a route** — set waypoints and speed, then walk it Once, on Loop, or Ping-pong.
- 🎲 **Generate a random walk** — pick a waypoint count and step distance.
- ⭐ **Save favorites** — reuse points and routes, sorted by Recent, A–Z, or your own order.
- ☁️ **Optional cloud** — edit routes in a web console and send them to your phone.

---

## 🚀 Get started

### 1. Install

Download the latest `kestrel-<version>-release.apk` from [Releases](https://github.com/narumiruna/kestrel/releases/latest) and install it.

Requires **Android 10 (API 29) or newer**.

### 2. Let Android use Kestrel as the mock location app

1. Open **Settings → About phone** and tap **Build number** seven times to unlock Developer Options.
2. Open **Settings → System → Developer options → Select mock location app**.
3. Choose **Kestrel**.

Without this step Kestrel can preview locations, but it cannot change the system location.

### 3. Turn off Google Location Accuracy (recommended)

Go to **Settings → Location → Location services → Google Location Accuracy** and turn it **off**.

Otherwise Google Play Services may override your mocked position using nearby Wi-Fi and cell towers.

### 4. Mock your first location

1. Open Kestrel and grant the location permissions it asks for on the **Map** tab.
2. Tap anywhere on the map, or tap **Choose a preview target → Coordinates** to enter coordinates or paste a supported Maps link.
3. Check the blue preview marker — nothing has changed yet.
4. Tap **Mock this point**.

Your device now reports that location. Use the notification to stop the mock. For a route, you can also pause and resume playback.

---

## 🗺️ Using Kestrel

A **preview** does not change the location Android reports. Switching tabs does not stop an active mock.

- **Routes** — tap several map locations to build a path, or tap the shuffle button to generate a random route. Tap the speed and mode summary to check the waypoint count or adjust your preview. Tap the round **Play route** button next to it to start. Control playback on the map, in the notification, or from the mini player below Favorites and Settings.
- **Replacing an active mock** — compare the details under **Current** and **After replacement**. Confirm to switch, or go back to the preview.
- **Favorites** — filter by All / Places / Routes, then tap a row to preview it. Use the magnifying glass to search and the three-dot menu to manage an item.
- **Settings** — map thumbnails are off by default to reduce memory use. Turn them on under **Map and startup → Map thumbnails**. A startup Favorite starts a saved point automatically but only previews a route. Cloud sync and Web remote control have separate statuses.

Full walkthrough: **[Kestrel Android guide](docs/android-app-guide.md)**.

---

## ☁️ Kestrel Cloud (optional)

Kestrel can sync saved places and routes to a self-hosted cloud, and a web console can send a location or route to your phone.

Remote control only works after you sign in on the phone and turn on **Settings → Web remote control**.
Because commands are delivered by polling, Kestrel must be open or already running its mock-location service to receive them.
Undelivered commands expire, and nothing can wake an app that Android has killed.

Route editing, sharing, and device commands are covered in the **[Kestrel Cloud guide](docs/web-cloud-guide.md)**. Account-level AI configuration, credential storage, and current provider availability are covered in [AI provider settings](docs/ai-provider-settings.md).

---

## ❓ Good to know

**The location does not change.**
Recheck **Developer options → Select mock location app**, and make sure Kestrel has location permission.

**The location keeps snapping back.**
Turn off Google Location Accuracy (step 3 above).

**Some apps still detect the real location.**
Apps protected by Play Integrity or SafetyNet can detect mock locations.
This is system-level behaviour that Kestrel does not try to bypass.

**How it works.**
Kestrel calls `LocationManager.addTestProvider()` and `setTestProviderLocation()` — Android's official mock-location mechanism.
A foreground service keeps the mock alive in the background, advancing along your route once per second.

---

## 🛠️ Development

Kestrel uses Gradle for `apps/android/` (Kotlin, Jetpack Compose, Material 3, MapLibre) and npm workspaces for `apps/backend/` (Hono, Prisma, PostgreSQL) and `apps/web/` (Next.js, Radix Themes, MapLibre GL).

**Prerequisites:** Android Studio, JDK 26 with `JAVA_HOME` set, and the Android SDK on `ANDROID_HOME` or `ANDROID_SDK_ROOT`.
Cloud development also requires Node.js 22 with npm and Docker with Compose.
Install [just](https://github.com/casey/just), then run `just` to list every recipe.

| Task | Command |
|---|---|
| Install Backend and Web dependencies | `npm ci` or `just node-install` |
| Build debug APK | `just build` |
| Build → install → launch on a device | `just br` |
| Run Android unit tests | `just test` |
| Run all Android checks and build the debug APK | `just android-verify` |
| Format Android + Web | `just format` |
| Check Android + Web formatting/lint | `just check`, `just lint` |
| Run complete Backend checks | `just backend-check` |
| Verify every workspace | `just verify` |
| Start / stop the local cloud stack | `just cloud-up`, `just cloud-down` |
| Follow logcat | `just log` |
| Install git hooks | `just hooks` |

`just cloud-up` starts PostgreSQL on `localhost:15432`, the backend API on `http://localhost:3300`, and the web console on `http://localhost:3301`, with `apps/backend/` and `apps/web/` bind-mounted for live reload.
If those ports are taken, copy `.env.example` to `.env` and adjust the `KESTREL_*_PORT` variables.

Open the repository root in Android Studio. The Gradle module is still `:app`.
Pure-Kotlin tests live in `apps/android/src/test/`; tests needing an Android context go in `apps/android/src/androidTest/`.

### npm workspaces

Run `npm ci` at the repository root on first use and after `package-lock.json` changes. This installs both workspaces and generates Prisma Client. The existing `just backend-install` and `just web-install` commands are aliases for `just node-install`.

Run `npm test`, `npm run lint`, `npm run typecheck` or `npm run build` at the root for both workspaces. Use `-w apps/backend` or `-w apps/web` to target one, for example `npm test -w apps/web`. Add dependencies with `npm install <package> -w <workspace>` and commit the workspace manifest and root lockfile together.

To run the services locally without the full Compose stack, use separate terminals at the repository root:

```bash
# Backend with the development database
npm run db:up -w apps/backend
npm run prisma:migrate:dev -w apps/backend
npm run start:dev -w apps/backend

# Web
npm run dev -w apps/web
```

### Project layout

```
apps/android/src/main/java/dev/narumi/kestrel/
├── core/
│   ├── data/        # DataStore Preferences, @Serializable schema
│   ├── library/     # Room database and sync models
│   ├── cloud/       # sign-in, sync, devices, remote control
│   ├── location/    # LatLng, Geo, MovementEngine, RouteGenerator,
│   │                #   LocationService, MockProviderManager, CoordParser
│   └── map/         # KestrelMap (MapLibre Compose wrapper), MapStyle
└── feature/         # map, favorites, options — the three main tabs

apps/backend/        # Hono + Prisma cloud backend
apps/web/            # Next.js cloud console
contracts/routes/    # shared Android and Backend test data
branding/            # icon source and default primary color contract
tools/               # android-memory, branding, browser, i18n, public-docs, release
docs/                # guides, operations, security, API
```

### CI and releases

`.github/workflows/ci.yml` always validates release metadata and selects workspace checks by changed paths. Changes to the root npm manifest or lockfile run the Backend, Web and i18n checks. Pushes to `main` run all checks.

Android, Backend and Web share one version. Include a [Changenote entry](.changenote/README.md) with each release-impacting change. Run `uvx changenote@0.16.0 status` to preview the next release.

The **Release PR** workflow maintains one PR with the version updates and `CHANGELOG.md`. **Merging the Release PR triggers both production deployment and signed APK publication.** See the [release checklist and recovery procedure](docs/operations.md#release-process).

`just release` builds a signed APK locally and requires the four `KESTREL_RELEASE_*` variables documented in [docs/operations.md](docs/operations.md).

Contributor conventions live in [AGENTS.md](AGENTS.md). Localization rules, language coverage, and translation checks are in [docs/i18n.md](docs/i18n.md).

---

## 📄 License

[GNU Affero General Public License v3.0](LICENSE)
