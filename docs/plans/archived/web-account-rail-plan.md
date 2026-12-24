# Web account rail and split settings

Created: 2026-12-24
Updated: 2026-12-24

## Goal

Open Account settings directly from the map (B1). Keep the workspace rail, replace the Library panel with a settings sidebar of the same width and put the selected category in the main pane (A1). Keep the existing security and AI flows.

## Plan

- [x] Share the rail between Map and Account. Route the Account link through the existing draft guard and check return navigation for Library, Editor and New.
- [x] Move the username and confirmed sign-out into the sidebar. Keep the category and security fragments, mounted controls, and localized settings. Add the two illustrated appearance choices.
- [x] Update the user guide, release note, navigation tests and isolated Chrome regression for the direct entry and exit flow.

## Completion Checklist

- [x] Node.js 22.23.4: `just web-check`, `just web-lint`, `just web-test` (392 passed), `just web-typecheck`, `just web-build` and `just i18n-check` (18 locales) passed. Biome reported 43 warnings.
- [x] At 1440 × 900, `node scripts/verify-web-review-browser.mjs` passed 54 checks with no runtime exceptions, including draft cancellation, direct entry, Editor return and sign-out confirmation. Separate Traditional Chinese fixture checks covered the category links, Escape, New Place, Library filter and selection, closed panel return and sign-out focus restoration.

## External Handoff

- **Language reviewers** — Review new category summaries under the existing [localization review policy](../../i18n.md). Automated catalog checks cover structure only.
