# Kestrel A6 Flow Feather icon

Created: 2026-12-25
Updated: 2026-12-25

## Goal

Use the selected A6 (流羽) falcon in the Android launcher and Web favicon and brand marks. Keep Android themed icons, notification icons and tinted in-app marks legible without color. Do not add binary artwork or change device state.

## Plan

- [x] Traced the selected A6 image in `branding/kestrel-icon.json`. Both renderers use the same 16 gradient layers. The monochrome path uses the silhouette with two cutouts.
- [x] Switched `KestrelMark` to `ic_launcher_monochrome`. Updated `branding/README.md` and `.changenote/flow-feather-icon.md`.
- [x] Compared A6 and the generated SVG in Chrome at 16, 24, 36 and 52 px. Browser previews derived from the Android XML placed the color and monochrome contours within 31.6 dp of center (33 dp limit). No device was used.

## Completion Checklist

- [x] `just icons-check` and `git diff --check` passed. An isolated regeneration matched all four text files byte for byte. The generator rejected duplicate IDs, a missing silhouette, a one-color gradient and a stale favicon.
- [x] `just android-check`, `just android-lint`, `just android-resource-lint`, `just android-test` (307 tests) and `just android-build` passed. The APK includes both launcher variants and all 16 gradients.
- [x] Node.js 22: `just web-check`, `just web-lint` (43 existing warnings), `just web-test` (397 tests), `just web-typecheck` and `just web-build` passed. Chrome loaded the same SVG for the favicon and 52 px login brand image.
