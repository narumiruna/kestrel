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

Send [`AssistantRunInput`](../backend/src/route-assistant/route-assistant.models.ts) as JSON. See the [request validator](../backend/src/route-assistant/route-assistant.validation.ts) for required fields, allowed properties, and numeric bounds.

- `snapshot.waypoints` is the full ordered draft, including events. `capturedAt` is Unix time in milliseconds. `png` is the base64-encoded PNG.
- `view.center` is longitude, latitude; `bounds` is west, south, east, north. `width` and `height` are output PNG pixels. `pixelScale` is canvas backing pixels per CSS pixel.
- `transform.origin` uses normalized Mercator coordinates.
- Never reuse a run ID.
- Increase `draftGeneration` monotonically. It prevents the UI from applying stale results but does not provide server-side compare-and-swap protection for route writes across tabs.
- Match the settings and connection generations to the server's saved selection and connection.

### PNG and upload limits

Include one [PNG](../backend/src/route-assistant/route-assistant.png.ts). The chunk limit bounds parser metadata overhead. Invalid or oversized input fails before inference. Set the [route-write limit](operations.md#ingress-and-streaming) separately so full-precision paths can be saved.

Upload deadlines cover authentication and reception, not inference. Timeout returns `UPLOAD_TIMEOUT` (408); capacity exhaustion returns `UPLOAD_BUSY` (429). The [Web](../web/lib/boundedUpload.ts) and [Backend](../backend/src/http/bounded-upload.ts) limits apply per process and do not bound all native allocations.

Camera, dimensions, style, or draft changes before submission require explicit recapture. Later camera-only changes cannot replace a submitted snapshot.

### Frozen conversion and provider boundary

Use flat zero-pitch Mercator. Normalize `u,v` against `mapRect`, excluding the attribution footer. Keep coordinate precision; do not simplify geometry.

Supply independent checks covering all four quadrants. See the [capture transform](../web/components/route-assistant/capture.ts) and [validation rules](../backend/src/route-assistant/route-assistant.validation.ts) for projection and marker tolerances.

Resolve date-line wrapping against the frozen view center, even for non-repeated views wider than 180°. A visible leg spanning half a longitude world requires intermediate visible points. Otherwise, short-arc playback could leave the captured area. Never convert against a later live camera. Conversion accuracy does not establish road accuracy.

Full snapshot coordinates, events, bindings, and conversion metadata stay inside the authenticated application. The initial user message to the provider contains only the confirmed PNG, bounded request, output dimensions, map rectangle, visible marker references/labels/positions, and optional loop target. It excludes full draft coordinates, off-screen draft content, Places, devices, and previous images. The provider can still infer precise positions from the image. Image charges and provider retention are governed by the user's provider/account terms; transient local storage and cache settings do not guarantee upstream deletion or no training.

The model can call only `submit_path` or `ask_for_clarification`. Arbitrary model latitude/longitude, endpoints, tool names, or extra fields are not permitted. No external search, routing, geocoding, geographic-memory lookup, shell, filesystem, or arbitrary HTTP tools are exposed.

[Path conversion](../backend/src/route-assistant/route-assistant.geometry.ts) must preserve events on retained and moved waypoints. Retained off-screen points must keep their original neighbors and boundary position so they cannot create unseen connections.

## NDJSON response

Each UTF-8 line is one complete JSON [`AssistantEvent`](../backend/src/route-assistant/route-assistant.models.ts). Transport chunks need not align with lines. Partial lines or partial proposals must never alter a draft. Require the matching binding, terminal `done`, and clean stream end before enabling Apply.

The stream exposes safe status labels, a complete validated proposal or clarification, generic error codes, and completion. It never exposes raw provider responses, thinking, tool arguments, credentials, images, or logs. An error after stream start is an NDJSON event, not a new HTTP status.

## Budgets, failure, and cancellation

See the [run and loop limits](../backend/src/route-assistant/route-assistant.models.ts). Measure distance from the final direct segments, not a road service or model estimate. Reject invalid or excessive candidates instead of truncating or silently simplifying them.

Concurrency, rate limits, and recent IDs are **single-Backend-process limits**, not distributed coordination. `RA_BUSY` (429) can indicate rate, concurrency, or recent-ID capacity. A reused run ID can return `RA_DUPLICATE_RUN` (409).

Before streaming, assistant errors return generic JSON, for example `{ "code": "RA_INVALID_INPUT", "message": "RA_INVALID_INPUT" }`.

Safe `AI_*` settings/authentication codes can also occur. Authentication and body/proxy rejection can precede assistant error handling; do not assume every non-2xx response has this JSON shape. Never display raw upstream error text.

Stop, request abort, and stream cancellation act locally. Disconnect is not proof that provider processing stopped. There is no exactly-once billing, provider cancellation, or refund guarantee.

Invalidate captures and results when the draft changes (even after edit → Undo or a successful Save), the route changes, the user discards the draft, settings or the selected credential change, the user signs out, or the run times out or is cancelled. Ignore late events. Require an explicit new capture and run instead of rebasing automatically.

Before Submit and Apply, recheck saved AI settings with a bounded wait. An active OAuth refresh does not change the credential generation or cancel a run. Terminal failure, replacement, and disconnect still invalidate it.

**Apply** changes only the path. You can use it once per proposal, and not during Save or an active credential refresh. Confirm removal of any waypoint with events. Only a manual Save persists the route. Chat, images, and proposals do not survive a restart.

## Persistent attribution and licensing

Only OSM-derived capture is enabled; Esri satellite capture is disabled pending owner permission. See [official source evidence and obligations](route-assistant-source-terms.md). Keep `© OpenStreetMap contributors` and `https://www.openstreetmap.org/copyright` in the image and retain application-level route credit after Apply/Save and across base-style changes.

Public/API route consumers must retain applicable OSM credit and ODbL obligations when displaying or redistributing derived data. The assistant does not grant a different source license. A future source needs its own permission and output-attribution review before capture is enabled.
