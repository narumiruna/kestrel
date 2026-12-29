# Route assistant API

The assistant returns an approximate visual path for explicit review and Apply. It does not save a route, issue a device command, verify roads, geocode, or provide navigation. See the [user guide](web-cloud-guide.md#suggest-a-path-from-a-screenshot), [source terms](route-assistant-source-terms.md), and [operations requirements](operations.md#route-assistant-operations).

## Authentication and transport

- `POST /ai/route-assistant/runs` accepts `application/json` and returns `application/x-ndjson; charset=utf-8`.
- `DELETE /ai/route-assistant/runs/:id` cancels an active run and returns JSON `{ "ok": true }`.
- Both endpoints require `Authorization: Bearer <access-token>` bound to the authenticated owner and session. Browser clients prefix these paths with `/api/backend`. Never put credentials in a URL.
- The Backend checks the supplied `userId` and `sessionId` against the authenticated identity. These fields do not authenticate the caller. Existing routes must belong to that user and must not be deleted. New drafts use `new:<UUID>`.
- The user's saved AI settings determine the provider, model, thinking level, connection, and credentials. Requests cannot override them. The selected operation must support chat with images. There are no shared credentials, approval gates, silent substitutions, or text-only fallbacks.
- Responses use `Cache-Control: no-store` and `Referrer-Policy: no-referrer`. The stream additionally uses `no-transform` and `X-Accel-Buffering: no`. No automatic retry or run replay is supported.

## Typed JSON request

Send [`AssistantRunInput`](../backend/src/route-assistant/route-assistant.models.ts) as JSON: `{ request, snapshot, loopTargetMeters }`. Fields are required unless marked `?`. Objects reject unknown properties. Numbers must be finite. See the [request validator](../backend/src/route-assistant/route-assistant.validation.ts) for exact bounds.

- `snapshot.waypoints` is the full ordered draft, including events. `capturedAt` is Unix time in milliseconds. `png` is the base64-encoded PNG.
- `view.center` is longitude, latitude; `bounds` is west, south, east, north. `width` and `height` are output PNG pixels. `pixelScale` is canvas backing pixels per CSS pixel.
- `transform.origin` uses normalized Mercator coordinates.

Use nonempty IDs of at most 128 characters. Never reuse a run ID. Generations must be integers from 0 to 2,147,483,646.

- Increase `draftGeneration` monotonically. It prevents the UI from applying stale results but does not provide server-side compare-and-swap protection for route writes across tabs.
- Match the settings and connection generations to the server's saved selection and connection.

Request and waypoint limits:

| Field | Requirement |
| --- | --- |
| `request` | 1–2000 characters |
| `loopTargetMeters` | null or 100–20,000 meters |
| Points | 0–1000 in the captured draft; 2–1000 in the final proposal |
| Waypoints | Unique IDs; latitude −90…90, longitude −180…180 |
| Events | Speed must be null or positive. Pause must be null or nonnegative. |
| Visible markers | IDs must resolve to unique captured waypoints. Labels are at most 128 characters. |

### PNG and upload limits

Limit the complete JSON body to **4 MiB**. Include exactly one PNG:

- At most **2 MiB** before base64 encoding and **1600 pixels per side**.
- 8-bit RGB or RGBA, non-interlaced.
- At most **1024 chunks** to bound parser metadata overhead.

Invalid or oversized input fails before inference. Route POST/PATCH bodies have a separate **256 KiB** cap so users can save 1000-point paths at full precision.

At each hop, large uploads have an absolute **15-second authentication-and-reception deadline**, **16 admitted requests**, and a shared **32 MiB retained raw-buffer budget** per process. Timeout returns `UPLOAD_TIMEOUT` (408); capacity exhaustion returns `UPLOAD_BUSY` (429). These controls do not shorten the inference deadline or promise a limit on all native allocations.

Capture wait is at most **5 seconds**; submission age is at most **120 seconds** (server permits at most 5 seconds of future clock skew). The UI releases the submitted review image **10 minutes after capture**. Camera, dimensions, style, or draft changes before submission require explicit recapture. Later camera-only changes cannot replace a submitted snapshot.

### Frozen conversion and provider boundary

Only flat zero-pitch Mercator is supported. `mapRect` excludes the 40-pixel attribution footer. Strict normalized positions `u,v` are inclusive 0…1, with output positions `x = left + u * width`, `y = top + v * height`. The frozen affine conversion is `origin + u*xAxis + v*yAxis`. Keep coordinate precision; do not simplify geometry.

Supply 4–32 independent checks covering all four quadrants. Each check pairs a normalized position with its Mercator `x,y`. Inverse round-trip error and visible marker position error must each be at most **0.25 output pixels**. Reject singular transforms, unsupported pitch or projection, out-of-range positions, and repeated-world ambiguity.

Resolve date-line wrapping against the frozen view center, even for non-repeated views wider than 180°. A visible leg spanning half a longitude world requires intermediate visible points. Otherwise, short-arc playback could leave the captured area. Never convert against a later live camera. Conversion accuracy does not establish road accuracy.

Full snapshot coordinates, events, bindings, and conversion metadata stay inside the authenticated application. The initial user message to the provider contains only the confirmed PNG, bounded request, output dimensions, map rectangle, visible marker references/labels/positions, and optional loop target. It excludes full draft coordinates, off-screen draft content, Places, devices, and previous images. The provider can still infer precise positions from the image. Image charges and provider retention are governed by the user's provider/account terms; transient local storage and cache settings do not guarantee upstream deletion or no training.

The model can call only `submit_path` or `ask_for_clarification`. Arbitrary model latitude/longitude, endpoints, tool names, or extra fields are not permitted. No external search, routing, geocoding, geographic-memory lookup, shell, filesystem, or arbitrary HTTP tools are exposed.

Reject duplicate or unsafe references. Handle points as follows:

- `retain`: Keep the exact captured coordinates, identity, and events. An off-screen point must also keep its original neighbors and boundary position so it cannot create an unseen connection.
- `image` with a `draftId`: Move only a visible captured point and preserve its events.
- New points: Set speed and pause to null.

## NDJSON response

Each UTF-8 line is one complete JSON [`AssistantEvent`](../backend/src/route-assistant/route-assistant.models.ts). Transport chunks need not align with lines. Partial lines or partial proposals must never alter a draft. Require the matching binding, terminal `done`, and clean stream end before enabling Apply. The client caps the complete event stream at **512 KiB**.

The stream exposes safe status labels, a complete validated proposal or clarification, generic error codes, and completion. It never exposes raw provider responses, thinking, tool arguments, credentials, images, or logs. An error after stream start is an NDJSON event, not a new HTTP status.

These schematic examples use non-sensitive placeholders and omit image data. To submit a request, replace the snapshot placeholder with the typed capture object.

```http
POST /ai/route-assistant/runs
Authorization: Bearer <access-token>
Content-Type: application/json
```

```json
{"request":"Trace the visible path between the marked points.","snapshot":"<AssistantSnapshot object from explicit capture; not a literal string>","loopTargetMeters":null}
```

Example stream line:

```json
{"binding":"<same complete AssistantBinding object>","type":"status","status":"working"}
```

## Budgets, failure, and cancellation

A run has a **90-second** deadline. See the [run budgets](../backend/src/route-assistant/route-assistant.models.ts) for model, tool, and candidate limits. Loop distance must be within **±10%** of the target, with endpoints at most **10 m** apart. Distance is computed from the final direct segments, not a road service or model estimate. Invalid or excessive candidates fail instead of truncation or silent simplification.

Concurrency, rate limits, and recent IDs are **single-Backend-process limits**, not distributed coordination. Each user can have one active run and start four per minute. A process admits four active runs. `RA_BUSY` (429) can indicate rate, concurrency, or recent-ID capacity. A reused run ID can return `RA_DUPLICATE_RUN` (409).

Before streaming, assistant errors return generic JSON, for example `{ "code": "RA_INVALID_INPUT", "message": "RA_INVALID_INPUT" }`.

Safe `AI_*` settings/authentication codes can also occur. Authentication and body/proxy rejection can precede assistant error handling; do not assume every non-2xx response has this JSON shape. Never display raw upstream error text.

Stop, request abort, and stream cancellation act locally. Disconnect is not proof that provider processing stopped. There is no exactly-once billing, provider cancellation, or refund guarantee.

Invalidate captures and results when the draft changes (even after edit → Undo or a successful Save), the route changes, the user discards the draft, settings or the selected credential change, the user signs out, or the run times out or is cancelled. Ignore late events. Require an explicit new capture and run instead of rebasing automatically.

Before Submit and Apply, recheck saved AI settings with a bounded wait. An active OAuth refresh does not change the credential generation or cancel a run. Terminal failure, replacement, and disconnect still invalidate it.

**Apply** changes only the path. You can use it once per proposal, and not during Save or an active credential refresh. Confirm removal of any waypoint with events. Only a manual Save persists the route. Chat, images, and proposals do not survive a restart.

## Persistent attribution and licensing

Only OSM-derived capture is enabled; Esri satellite capture is disabled pending owner permission. See [official source evidence and obligations](route-assistant-source-terms.md). Keep `© OpenStreetMap contributors` and `https://www.openstreetmap.org/copyright` in the image and retain application-level route credit after Apply/Save and across base-style changes.

Public/API route consumers must retain applicable OSM credit and ODbL obligations when displaying or redistributing derived data. The assistant does not grant a different source license. A future source needs its own permission and output-attribution review before capture is enabled.
