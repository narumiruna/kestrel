# Manage Backend and Web with npm workspaces

Created: 2026-12-21
Updated: 2026-12-21

## Goal

Install and run `backend/` and `web/` from the repository root with one npm lockfile. Keep Android on Gradle and keep the existing package names and release versions.

## Plan

- [x] Identify consumers of both lockfiles and workspace-local binaries. CI, Docker, `justfile`, version bumps and the MapLibre asset route depend on the current layout.
- [x] Define private root workspaces and move npm overrides to the root. All 938 distinct dependency integrity hashes match the previous locks.
- [x] Update local commands, asset resolution, CI, image builds, release tooling and setup documentation to use the shared install. A clean install now generates Prisma Client before checks run.

## Rollback / Recovery

If the workspace install breaks a build, revert the manifest, lockfile and tooling changes together and verify each previous workspace with its own `npm ci`. No deployment or database change is required.

## Completion Checklist

- [x] Node.js 22.23.4: `npm ci`, `just backend-check` (517 unit and 21 e2e tests), offline AI fixtures, `just web-verify` (366 tests) and `just i18n-check` (18 locales) passed. Both MapLibre assets match the locked files byte for byte.
- [x] Both scoped installs, both Compose configuration checks and both Docker builds passed without starting services.
- [x] A temporary patch bump updated both manifests and their shared lock entries to 0.10.1. A mismatched version was rejected before any file changed.
