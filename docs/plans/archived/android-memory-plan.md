# Reduce Android memory use

Created: 2026-12-27
Updated: 2026-12-27

## Goal

Reduce the memory retained by the map, previews and library screens without interrupting mock playback, changing saved data or dropping features. Start from the default-off thumbnail preference in `0e152ca`.

## Context

Two scrolls with thumbnails enabled left seven native snapshot threads on the test device. With thumbnails off the installed debug APK also experienced a background low-memory kill during system-wide memory pressure. These observations do not establish one cause for all process exits.

## Plan

- [x] Check MapLibre 13.8.0 and Room ownership. Identify resources retained after stop and full-library reads used only for labels.
- [x] Scope native map resources and physical location listeners to visible use. Preserve the camera and pending targets; do not change the foreground service. Disable speculative tile loading and cross-zoom tile retention.
- [x] Serialize opt-in thumbnail work and reuse a renderer after completed success or error callbacks. Skip queued offscreen rows, cancel at surface stop and prevent callbacks from crossing rows. Verify using a fake renderer.
- [x] Avoid reading every waypoint for the map, player and collapsed Settings. Keep names reactive by ID and load full records for preview and editing. Check sorting and route order.
- [x] Update the Android guide and release note. Compare existing Compose previews with the unchanged parent revision, without overwriting local reference images.

## Completion Checklist

- [x] Verify lifecycle, snapshot, camera and library behavior with focused tests and compile the Android interaction tests.
- [x] Run `just android-check`, `just android-lint`, `just android-test`, `just android-build` and the parent-based screenshot comparison. Check the final diff.

## Verification

- MapLibre 13.8.0 allocates a [thread per snapshotter](https://github.com/maplibre/maplibre-native/blob/android-v13.8.0/platform/default/src/mln/map/map_snapshotter.cpp#L147-L155). The Android SDK [resets callbacks after delivery](https://github.com/maplibre/maplibre-native/blob/android-v13.8.0/platform/android/MapLibreAndroid/src/main/java/org/maplibre/android/snapshotter/MapSnapshotter.kt#L666-L688). `SnapshotSlotTest` verifies serial reuse across 100 successes and 100 completed tile errors, skipped rows, startup failure and cancellation at stop.
- The generated Room label query observes only `library_items`, `places` and `routes`. The SQL passed an in-memory SQLite check for selection by ID, duplicate names, rename, missing IDs and count, with no waypoint or revision tables.
- For an ordered 1,000-waypoint route, a Java 26 host probe compared debug classes against `0e152ca` with `ThreadMXBean.getCurrentThreadAllocatedBytes()` over 1,000 iterations after warm-up. The distance path without thumbnails went from 41,312 to 0 allocated bytes per call. With a 134 × 134 thumbnail frame, the combined distance and projection path went from 164,480 to 99,208 bytes per call. Distances matched. These are temporary JVM allocations, not app memory, GPU use or Android runtime results.
- 310 JVM tests passed. Formatting, Detekt, Android lint, debug APK and Android test APK builds passed. All 36 Compose previews passed `just android-ui` in an isolated source copy against clean renders of `0e152ca`. Local ignored images were not changed. `MapCameraRestorationTest` and `LibraryLabelsTest` compiled but were not run on hardware.
- With thumbnails off, a debug build on a moto g34 5G running Android 15 measured 202.5 MiB PSS and 115.3 MiB GPU memory on the foreground map. After 90 seconds with the screen locked, the same process measured 126.7 MiB PSS and 13.6 MiB GPU memory. These are two samples from one run, not a comparison between versions. Do not add the two memory counters together.

## External Handoff

- **Device owner** — For a version comparison, use an approved disposable device or a backed-up update. Compare GPU memory, snapshot threads and PSS across the same viewport, Favorites scrolls and background/resume cycles on both builds. Confirm mock continuity, camera restoration and correct thumbnails. The single lock-screen observation does not establish that Android will not terminate the app under memory pressure.
