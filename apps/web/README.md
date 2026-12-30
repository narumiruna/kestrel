# Kestrel Web Console

Next.js web console for the Kestrel cloud backend.

## Local development

Run `npm ci` at the repository root. Start the Hono API, then run this command from `apps/web/`:

```bash
npm run dev
```

The console runs on `http://localhost:3301` and rewrites `/api/backend/*` to `http://localhost:3300` by default.

Set a custom API origin with:

```bash
KESTREL_API_BASE_URL=http://localhost:3300 npm run dev
```

## Current scope

- Register + TOTP setup.
- Username/password + TOTP or recovery-code login.
- Optional provider-neutral OIDC login through the Kestrel backend; see [`docs/oidc.md`](../../docs/oidc.md).
- LocalStorage-backed access/refresh session with one retry after refresh.
- Authenticated dashboard shell and logout.
- One MapLibre workspace for Places and Routes. Switch between Library and Editor on the left without losing drafts. The bottom bar remains available when the panel is closed.
- Library supports search, filters, sorting, details, sharing, deletion, and adding saved Places to the current route. Existing `/dashboard/library`, `/dashboard/library/places`, and `/dashboard/library/routes` URLs open the corresponding filter on the map.
- Route editing: click the map or enter coordinates, drag markers, manage waypoints, Undo/Redo, Reverse route, and Close loop.
- Route draft change summaries, default speed/mode/public flag, metadata-preserving revisions, and saved/draft clarity for Share and Android Device actions.
- Place and route share-link controls in the dashboard: create, disable/re-enable, copy URL, and open the public page.
- Public share page for place and latest route snapshots with map preview and signed-in copy-to-library action.

See the user-facing [Kestrel Cloud route editing guide](../../docs/web-cloud-guide.md) for path tools, playback modes, draft/saved behavior, keyboard alternatives, and recovery.

## Localization

The UI supports 18 languages with English as the first-use and fallback language. Language selection is available in **Account → Preferences**, on the login page, and on public share pages. It is stored in a site cookie, not in the account.

See [internationalization rules and checks](../../docs/i18n.md) before changing UI messages or translations. Existing URLs and sign-in callback paths do not use language prefixes.

## Public API documentation

The canonical sources at the repository root are:

- `docs/remote-control-api.md`
- `docs/device-session-security.md`
- `docs/android-qr-login-api.md`

All three are published to keep their relative links valid. Do not edit their
generated copies in `apps/web/public/docs/`.

After a source change, run these commands from the repository root:

```bash
just public-docs
just public-docs-check
```

Include the generated Markdown files with the source change. The Web image
copies `apps/web/` and the root npm files, not `docs/`, so the generated files must
remain in Git. The `--check` command fails for missing or stale copies and writes no files.

## Focused browser regression

`tools/browser/verify-web-review-browser.mjs` checks upload limits, password retry, library request ordering, map and panel continuity, dialog focus, sharing, coordinate editing, cross-tab refresh, draft exits, direct Account navigation, panel and item restoration after a retry or deletion, and confirmed sign-out through Chrome DevTools Protocol. It uses in-memory fixtures, intercepts external page requests, and writes captures outside Git. It does not use a database, real account, AI provider, or physical device.

Start each command block at the repository root. Use separate terminals for the two servers:

```bash
node tools/browser/web-review-browser.fixture.mjs
```

```bash
cd apps/web
npm run build
KESTREL_API_BASE_URL=http://127.0.0.1:4330 ../../node_modules/.bin/next start --hostname 127.0.0.1 --port 4331
```

Start an isolated headless Chrome profile with remote debugging on port `9335`. Use `--disable-background-networking` and `--no-first-run`; use `--use-gl=angle --use-angle=swiftshader --enable-unsafe-swiftshader` when hardware WebGL is unavailable. Then run:

```bash
node tools/browser/verify-web-review-browser.mjs
```

Restart the fixture before each run. The checks use a 1440×900 light-mode viewport. Synthetic tiles do not verify live basemap availability.

For the Route Assistant check, stop both servers first. The [offline fixture](../backend/test/route-assistant-browser.fixture.cjs) lists the replacement Backend and Web commands. Start them on the same ports, then run `node tools/browser/verify-route-assistant-browser.mjs core` from the repository root with the isolated Chrome profile.

## Validation

Run the `just` commands from the repository root and the `npm` commands from `apps/web/`.

```bash
just i18n-check
just web-format
just web-check
just web-lint
cd apps/web
npm test
npm run typecheck
npm run build
```
