# Route assistant API

The assistant returns an approximate visual path for explicit review and Apply. It does not save a route, issue a device command, verify roads, geocode, or provide navigation. See the [user guide](web-cloud-guide.md#suggest-a-path-from-a-screenshot), [source terms](route-assistant-source-terms.md), and [operations requirements](operations.md#route-assistant-operations).

## Authentication and transport

- `POST /ai/route-assistant/runs` accepts `application/json` and returns `application/x-ndjson; charset=utf-8`.
- `DELETE /ai/route-assistant/runs/:id` cancels an active run and returns JSON `{ "ok": true }`.
- Both require `Authorization: Bearer <access-token>` bound to the authenticated owner and session. Browser clients use `/api/backend` before these paths. Never put credentials in a URL.
- Client `userId` and `sessionId` are binding assertions, not authentication. Backend compares them to authentication. Existing routes must belong to that user and not be deleted. New drafts use `new:<UUID>`.
- Provider, model, thinking, connection, and credentials come from that user's saved personal AI settings. They are not request-selectable. The selected operation must be image-capable chat. No shared credentials, approval gate, silent substitution, or text-only fallback is available.
- Responses use `Cache-Control: no-store` and `Referrer-Policy: no-referrer`. The stream additionally uses `no-transform` and `X-Accel-Buffering: no`. No automatic retry or run replay is supported.

## Typed JSON request

Send [`AssistantRunInput`](../backend/src/route-assistant/route-assistant.models.ts) as JSON: `{ request, snapshot, loopTargetMeters }`. Fields are required unless marked `?`. Objects reject unknown properties. Numbers must be finite. See the [request validator](../backend/src/route-assistant/route-assistant.validation.ts) for exact bounds.

- `snapshot.waypoints` is the full ordered draft, including events. `capturedAt` is Unix time in milliseconds. `png` is the base64-encoded PNG.
- `view.center` is longitude, latitude; `bounds` is west, south, east, north. `width` and `height` are output PNG pixels. `pixelScale` is canvas backing pixels per CSS pixel.
- `transform.origin` uses normalized Mercator coordinates.

Increase `draftGeneration` monotonically. Settings and connection generations must match the server's saved selection and connection. IDs are nonempty strings up to 128 characters; generations are integers from 0 to 2,147,483,646. Do not reuse run IDs. Client draft generations prevent stale UI application; they do not add server-side cross-tab route-write compare-and-swap protection.

The request is nonempty, at most 2000 characters. A loop target is null or 100–20,000 meters. Captured drafts can contain 0–1000 points; final proposals require 2–1000. Waypoint IDs are unique. Latitude is −90…90, longitude −180…180, non-null speed is positive, and non-null pause is nonnegative. Visible marker IDs must resolve to unique captured waypoints; labels are bounded to 128 characters.

### PNG and upload limits

The complete JSON body is at most **4 MiB**. Exactly one PNG is required, at most **2 MiB** before base64 encoding and **1600 pixels per side**. Only RGB/RGBA, 8-bit, non-interlaced PNG is accepted. PNG chunks are limited to **1024** to bound parser metadata overhead. Invalid or oversized input fails before inference. Route POST/PATCH bodies have a separate **256 KiB** cap to preserve full-precision 1000-point saves.

At each hop, large uploads have an absolute **15-second authentication-and-reception deadline**, **16 admitted requests**, and a shared **32 MiB retained raw-buffer budget** per process. Timeout returns `UPLOAD_TIMEOUT` (408); capacity exhaustion returns `UPLOAD_BUSY` (429). These controls do not shorten the inference deadline or promise a limit on all native allocations.

Capture wait is at most **5 seconds**; submission age is at most **120 seconds** (server permits at most 5 seconds of future clock skew). The UI releases the submitted review image **10 minutes after capture**. Camera, dimensions, style, or draft changes before submission require explicit recapture. Later camera-only changes cannot replace a submitted snapshot.

### Frozen conversion and provider boundary

Only flat zero-pitch Mercator is supported. `mapRect` excludes the 40-pixel attribution footer. Strict normalized positions `u,v` are inclusive 0…1, with output positions `x = left + u * width`, `y = top + v * height`. The frozen affine conversion is `origin + u*xAxis + v*yAxis`. Keep coordinate precision; do not simplify geometry.

Independent checks contain normalized positions and their Mercator `x,y`. Supply 4–32 checks covering all four quadrants. Inverse round-trip error must be at most **0.25 output pixels**. Visible marker positions must meet the same tolerance. Reject singular transforms, unsupported pitch/projection, out-of-range positions, and repeated-world ambiguity. Date-line wrapping resolves against the frozen view center, including non-repeated views wider than 180°. A visible leg spanning half a longitude world requires intermediate visible points; otherwise stored short-arc playback could leave the captured area. Conversion accuracy is not road accuracy; never convert against a later live camera.

Full snapshot coordinates, events, bindings, and conversion metadata stay inside the authenticated application. The initial user message to the provider contains only the confirmed PNG, bounded request, output dimensions, map rectangle, visible marker references/labels/positions, and optional loop target. It excludes full draft coordinates, off-screen draft content, Places, devices, and previous images. The provider can still infer precise positions from the image. Image charges and provider retention are governed by the user's provider/account terms; transient local storage and cache settings do not guarantee upstream deletion or no training.

The model can call only `submit_path` or `ask_for_clarification`. Arbitrary model latitude/longitude, endpoints, tool names, or extra fields are not permitted. No external search, routing, geocoding, geographic-memory lookup, shell, filesystem, or arbitrary HTTP tools are exposed.

A `retain` entry preserves exact captured coordinates, identity, and events, including unchanged off-screen points. An `image` entry with a `draftId` moves only a visible captured point and preserves its events. New points receive null speed/pause. Duplicate or unsafe references fail. A retained off-screen point must keep its original neighbors and boundary position; it cannot create an unseen connection.

## NDJSON response

Each UTF-8 line is one complete JSON [`AssistantEvent`](../backend/src/route-assistant/route-assistant.models.ts). Transport chunks need not align with lines. Partial lines or partial proposals must never alter a draft. Require the matching binding, terminal `done`, and clean stream end before enabling Apply. The client caps the complete event stream at **512 KiB**.

The stream exposes safe status labels, a complete validated proposal or clarification, generic error codes, and completion. It never exposes raw provider responses, thinking, tool arguments, credentials, images, or logs. An error after stream start is an NDJSON event, not a new HTTP status.

These examples contain only non-sensitive placeholders; no image binary or base64 is included:

```http
POST /ai/route-assistant/runs
Authorization: Bearer <access-token>
Content-Type: application/json
```

```json
{"request":"Trace the visible path between the marked points.","snapshot":"<AssistantSnapshot object from explicit capture; not a literal string>","loopTargetMeters":null}
```

The example body is schematic, not a valid submission. Replace the snapshot placeholder with the typed capture object. Example stream line (also schematic):

```json
{"binding":"<same complete AssistantBinding object>","type":"status","status":"working"}
```

## Budgets, failure, and cancellation

A run has a **90-second** deadline. See the [run budgets](../backend/src/route-assistant/route-assistant.models.ts) for model, tool, and candidate limits. Loop distance must be within **±10%** of the target, with endpoints at most **10 m** apart. Distance is computed from the final direct segments, not a road service or model estimate. Invalid or excessive candidates fail instead of truncation or silent simplification.

Concurrency, rate limits, and recent IDs are **single-Backend-process limits**, not distributed coordination. Each user can have one active run and start four per minute. A process admits four active runs. `RA_BUSY` (429) can indicate rate, concurrency, or recent-ID capacity. A reused run ID can return `RA_DUPLICATE_RUN` (409).

Before streaming, assistant errors return generic JSON, for example `{ "code": "RA_INVALID_INPUT", "message": "RA_INVALID_INPUT" }`.

Safe `AI_*` settings/authentication codes can also occur. Authentication and body/proxy rejection can precede assistant error handling; do not assume every non-2xx response has this JSON shape. Never display raw upstream error text.

Stop, request abort, and stream cancellation act locally. Disconnect is not proof that provider processing stopped. There is no exactly-once billing, provider cancellation, or refund guarantee.

Invalidate captures and results on draft changes (including edit → Undo and successful Save), route switches, discard, settings or selected credential changes, logout, timeout, and cancellation. Ignore late events and require a new explicit capture/run; do not rebase automatically. Recheck saved AI settings with a bounded wait before Submit and Apply. An active OAuth refresh does not replace the credential generation or cancel a run; terminal failure, replacement, and disconnect still invalidate it.

Apply is single-use, path-only, and disabled during Save or an active credential refresh. Event-bearing waypoint removal requires confirmation. Existing manual Save remains the only route persistence action. Chat, images, and proposals are transient and do not resume after restart.

## Persistent attribution and licensing

Only OSM-derived capture is enabled; Esri satellite capture is disabled pending owner permission. See [official source evidence and obligations](route-assistant-source-terms.md). Keep `© OpenStreetMap contributors` and `https://www.openstreetmap.org/copyright` in the image and retain application-level route credit after Apply/Save and across base-style changes.

Public/API route consumers must retain applicable OSM credit and ODbL obligations when displaying or redistributing derived data. The assistant does not grant a different source license. A future source needs its own permission and output-attribution review before capture is enabled.
