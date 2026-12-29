# Kestrel plans

Top-level `*-plan.md` files are active. Closed or superseded plans live in `archived/`.

## Active files

- [Cross-platform localization](2026-10-18_cross-platform-i18n-plan.md) — support 18 languages on Android and Web, with English as the default, persistent language selection, complete catalogs, and regression checks.
- [Dependency refresh](dependency-refresh-plan.md) — Android, Backend, and Web upgrades are complete. All checks passed except Android screenshot comparison, which needs approved reference images. Keep the delivery PR in draft.
- [Behavior-preserving simplifications](2026-10-05_behavior-preserving-simplifications-plan.md) — [PR #327](https://github.com/narumiruna/kestrel/pull/327) delivered eight refactors. [PR #381](https://github.com/narumiruna/kestrel/pull/381) adds passing route-linkage and retry-cancellation tests. All non-screenshot workspace checks pass. Keep the plan active and the follow-up PR in draft: all 31 Android screenshot cases lack references, and the cause of the historical QR e2e failure is still unknown.
- [Android QR login](2026-09-23_android-qr-login-plan.md) — add short-lived Web-to-Android login with confirmation on both devices, independent retry-safe Android sessions, and no credentials in the QR code.
- [Web workspace information architecture](2026-09-23_web-workspace-information-architecture-plan.md) — clarify Map, Library, and Account ownership. Add panel-aware layout, Library preview, Account settings, and consistent manual-save behavior. The [2026-10-28 UI review and generated-image specification](../design/2026-10-28_web-workspace-review.md) prioritizes five verified findings: destructive Refresh, unguarded Back, lost Library context, Delete focus loss, and Route action hierarchy. Implementation remains open.
- [Android Favorites preview](2026-09-12_android-favorites-preview-polish-plan.md) — searchable, scrollable Favorites and direct preview saving are implemented. Keep the plan for development on another computer. Emulator verification is pending, and screenshot comparison needs approved reference images.
- [Android app workflows](2026-08-09_android-app-workflow-redesign-plan.md) — let users preview and confirm mock locations while preserving runtime, stored-data, cloud, remote-control, responsive, and accessibility behavior.

Other top-level plans: [Cloud route workflow](2026-10-18_cloud-route-workflow-plan.md), [Android emulator parity](android-emulator-parity-plan.md), [Android memory experiments](android-memory-experiments-plan.md), [Android memory adoption](android-memory-adoption-plan.md), and [consolidated package update](update-all-packages-plan.md).

## Archived work

The Justfile workflow refinement, Web UI/UX optimization loop, Web Map workspace/route-inspector plans, 2026-08-10 Web Route editor redesign, 2026-09-22 Route workspace UI review, and the 2026-07-15 Options, Favorites, Web Library, and cross-platform UI regression plans are complete and archived in `archived/`.

The [2026-10-05 Web UI feedback pass](archived/2026-10-05_web-ui-feedback-plan.md) is complete: screen-space route marker density, a compact mixed Library with sorting and contextual notes, and shared Account navigation with on-demand password changes. Web checks and isolated Chrome DevTools verification passed; the broader workspace information architecture plan remains active.

The [2026-10-05 Web workspace UI polish](archived/2026-10-05_web-workspace-ui-polish-plan.md) completes the remaining shared mockup refinements: Path/Playback tabs and read-only route preview, zoom-aware labels and selected-row synchronization, aligned Library columns, smaller panel rounding, and production-safe MapLibre worker modules. Node.js 22 Web gates and isolated Chrome DevTools checks passed; delivered in [PR #330](https://github.com/narumiruna/kestrel/pull/330).

The [2026-10-18 Web Account settings plan](archived/2026-10-18_web-account-settings-plan.md) is complete: Account settings is the first menu action, with Preferences and Security in a left-navigation layout. Web gates, 18-locale validation, and isolated Chrome DevTools checks passed; existing security state and API contracts remain unchanged.

The [2026-10-28 Project structure cleanup](archived/2026-10-28_project-structure-plan.md) is complete: canonical public API documentation, Account CSS and navigation ownership, application-level Android remote-control lifecycle wiring, and ignored build caches. All local checks passed; physical-device verification limits remain documented in the plan and [PR #368](https://github.com/narumiruna/kestrel/pull/368).

The [2026-10-28 Task-first Web place editing](archived/2026-10-28_web-place-editor-ux-plan.md) is complete: apply the generated design proposal to the Place inspector, separate saved-location actions, fix clipped completion controls, and preserve distinguishing Library link text. Web checks, all 18 catalogs, and 28 native Chrome checks passed; see [PR #369](https://github.com/narumiruna/kestrel/pull/369), based on #368.

The [Screenshot route assistant](archived/2026-10-22_route-assistant-plan.md) is complete: required reviewed images, user-owned image-capable chat inference, deterministic conversion, bounded approximate paths/loops, separate preview, and explicit Apply/manual Save. Backend, Web, Android, all 18 catalogs, and 102 production-build Chrome fixture checks passed. The former search/routing service requirements were withdrawn by the user's scope change, not implemented. Live providers, deployed edge behavior, device rendering, and satellite transfer permission remain unverified; satellite capture stays disabled.

The [2026-10-28 Web action-state review](archived/2026-10-28_web-action-state-review-plan.md) is implemented: request-owned Share state and read-only Retry, editor-owned command tracking across dialogs and Route tabs, matching-command Refresh, and 18-locale status messages. Node.js 22 Web checks passed with 241 tests and 332 Chrome checks. The archived plan retains external device limits and required human language review; keep the delivery PR in draft until language acceptance is recorded. PR #370's separate workspace findings remain open.

The [2026-10-28 Remote command rejection recovery](archived/2026-10-28_remote-command-rejection-plan.md) resolves PR #372's confirmed-rejection lock. The error remains visible, explicit sends can recover, and unknown submissions keep duplicate-send protection. All 264 Web tests and 66 Chrome fixture checks passed. The original language and physical-device acceptance limits remain.

The [Route assistant PR review fixes](archived/2026-10-29_route-assistant-review-plan.md) resolve PR #373's current-main conflict and unauthenticated stalled-upload finding. Both hops authenticate before buffering, set an upload deadline, and cap concurrent uploads and owned buffer space per process. Backend (509 unit / 21 e2e), Web (320 tests), offline SDK, 18-locale, and 109 production transport/Chrome checks passed. The branch is pushed and the evidence-backed review thread is resolved; deployed edge behavior remains unverified.

## Security references

- [Device and session security](../device-session-security.md) — trust boundaries, step-up rules, revocation semantics, and remote-command cancellation limits.
- [Remote control API](../remote-control-api.md) — Android device registration, playback-state reporting, command polling and acknowledgment, and device revocation.

## Rules

- Keep active plans small enough to act on.
- Archive completed or superseded plans immediately.
- Do not keep conditional or speculative ideas as unchecked active tasks; create a focused plan only when there is a concrete need.
- Avoid duplicate tracking: detailed tasks belong to one plan, while roadmap items should link to that evidence.
