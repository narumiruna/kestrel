# Patch Prisma’s MySQL driver

Created: 2026-12-23
Updated: 2026-12-23

## Goal

Address [Dependabot alert 28](https://github.com/narumiruna/kestrel/security/dependabot/28) without changing Kestrel’s PostgreSQL configuration or moving to a Prisma release candidate.

## Plan

- [x] Trace `mysql2` with `npm ls --package-lock-only --all mysql2`. Only the Backend Prisma CLI (`7.10.1`) pins `3.24.4`.
- [x] Scope the root override to `prisma@7.10.1` and run `npm update mysql2 --package-lock-only` with Node.js 22. The lockfile updates `mysql2` and `sql-escaper` and drops `named-placeholders`. Remove the override when upgrading Prisma to a release that uses a patched driver.

## Completion Checklist

- [x] `npm ci` and `npm ls --all` passed on Node.js 22.23.4. The only installed `mysql2` version is 3.27.0 (first patched: 3.25.0).
- [x] `npm audit` no longer reports `GHSA-f763-mv98-7rv9`. It still reports the separate `effect` advisory (`GHSA-7589-6fvf-x4pw`) through Prisma.
- [x] `just backend-check`, `npm run test:ai:integration --workspace backend`, `just web-verify` and `just i18n-check` passed with the shared lockfile.
