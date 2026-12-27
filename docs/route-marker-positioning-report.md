# Route Marker Positioning Fix Report

Date: 2026-06-28

## Summary

In the Web development environment, the sample Routes data rendered the route line correctly, but waypoint markers did not sit on the route line. The user-provided `image.png` showed markers drifting progressively to the right starting around marker 2, with later markers becoming more severely offset.

The issue has been fixed, and the user manually confirmed that the markers now sit on the route line.

## Impact

- Affected page: `/dashboard/routes`
- Affected component: MapLibre HTML markers in `RouteMapEditor`
- Main file: `web/app/globals.css`
- Route geometry and backend waypoint data were not affected; the route line itself used the correct coordinates.

## Investigation

1. Confirmed that the line and markers used the same waypoint coordinates. This ruled out ordering and swapped latitude/longitude as causes of the drift relative to the line.
2. Measured markers with Chrome DevTools Protocol:
   - Before the fix, the `transform: translate(...)` written by MapLibre did not match the actual `getBoundingClientRect()` center of each marker.
   - The error increased for marker 2, 3, 4, and so on, matching the behavior of marker elements still participating in inline layout before MapLibre transforms were applied.

## Root Cause

The rule `button.route-marker { position: relative; }` in `web/app/globals.css` was more specific than MapLibre's `.maplibregl-marker { position: absolute; }`. Both selectors matched the same button.

As a result, markers were no longer absolutely positioned. They stayed in normal inline flow, while MapLibre still applied `transform: translate(...)`. The transform was applied from the wrong inline-layout starting point, so each marker's inline width accumulated into a progressively larger offset.

## Fix

Removed `button.route-marker { position: relative; }` so MapLibre owns marker positioning again.

No route data changes, marker creation changes, or extra wrapper elements were needed.

## Verification

### Development environment

Used the dev web stack:

```bash
just webtest-up
```

Verified page:

```text
http://localhost:3401/dashboard/routes
```

### Automated measurement

Used Chrome DevTools Protocol to open the page, sign in with the dev `admin / admin` account, wait for route markers and the canvas to load, and measure whether each marker's actual center matched the translate target set by MapLibre.

Post-fix measurement:

```json
{
  "maxError": 0,
  "markers": [
    { "label": "1", "error": 0, "position": "absolute" },
    { "label": "2", "error": 0, "position": "absolute" },
    { "label": "3", "error": 0, "position": "absolute" },
    { "label": "4", "error": 0, "position": "absolute" },
    { "label": "5", "error": 0, "position": "absolute" },
    { "label": "6", "error": 0, "position": "absolute" },
    { "label": "7", "error": 0, "position": "absolute" }
  ]
}
```

### Screenshot verification

Captured the fixed view with Chrome DevTools:

```text
/tmp/kestrel-route-after.png
```

The screenshot confirmed that the center dots of markers 1–7 sit on the orange route line.

### Quality checks

Ran:

```bash
just web-check
cd web && npm run typecheck
```

Both passed.

## Prevention

Added a gotcha to `docs/MEMORY.md`: do not set `position` on `button.route-marker`; MapLibre marker positioning must be controlled by `.maplibregl-marker { position: absolute; }`.
