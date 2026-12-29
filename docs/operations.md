# Kestrel operations

## Production deployment

Use `compose.yaml` for production. Do not deploy with `compose.dev.yaml`; its bind mounts and watch processes are development-only.

The GitHub Actions secrets in the table are required, with these conditions:

- **OIDC:** `AUTH_OIDC_FLOW_ENCRYPTION_KEY` and `AUTH_OIDC_CLIENT_SECRET` are required only when OIDC is enabled.
- **Android QR login:** Keep `AUTH_ANDROID_QR_LOGIN_SECRET` set while creation is enabled and until existing attempts finish draining.
- **AI credentials:** Set `ENCRYPTION_KEY` for AI credential methods.

| Secret                          | Purpose                                                             | Rotation impact                                                                                                                                                                      |
| ------------------------------- | ------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `POSTGRES_USER`                 | PostgreSQL application/backup role                                  | Update PostgreSQL and deploy configuration together.                                                                                                                                 |
| `POSTGRES_PASSWORD`             | PostgreSQL role password                                            | Rotate in PostgreSQL first, then update the secret and redeploy.                                                                                                                     |
| `AUTH_ACCESS_TOKEN_SECRET`      | HMAC access-token signing                                           | Existing short-lived access tokens stop working; refresh sessions can obtain replacements.                                                                                           |
| `AUTH_ANDROID_QR_LOGIN_SECRET`  | Matching-code and retry-safe Android QR exchange derivation         | In-flight attempts and their bounded exchange recovery fail; completed sessions are unaffected. Drain creation and wait at least 25 minutes before removing or rotating it.        |
| `AUTH_OIDC_FLOW_ENCRYPTION_KEY` | Encrypts short-lived OIDC authorization state and exchange recovery | In-flight OIDC logins fail; existing sessions are unaffected. Configure only with all OIDC values.                                                                                   |
| `AUTH_OIDC_CLIENT_SECRET`       | OIDC confidential-client secret                                     | In-flight/new OIDC logins fail until both sides use the new secret.                                                                                                                  |
| `AUTH_TOTP_ENCRYPTION_KEY`      | Encrypts stored TOTP secrets                                        | Do not replace directly. Re-encrypt every stored TOTP secret during a maintenance migration, then update the secret.                                                                 |
| `ENCRYPTION_KEY`                | Encrypts stored AI credentials and authorization interaction data   | Keep the current key value when renaming the variable. Key rotation requires the maintenance procedure in [`ai-provider-settings.md`](ai-provider-settings.md).                       |

Use repository variables for `KESTREL_PUBLIC_URL`, `AUTH_ANDROID_QR_LOGIN_CREATION_ENABLED`, the OIDC issuer, client ID, and optional display name (see [`oidc.md`](oidc.md)). Set `KESTREL_PUBLIC_URL` to the HTTPS Web origin only. Use loopback HTTP only for development. Do not rely on a local `.env` for deployment.

Generate a dedicated QR secret without reusing access-token, TOTP, or OIDC keys:

```bash
openssl rand -base64 32
```

Before enabling Android QR login, apply source-aware ingress limits to `POST /api/backend/auth/android-login-attempts/:attemptId/claim` and `/exchange`. Ingress limits are required to protect against volumetric abuse. Do not log request bodies, fragments, or query strings.

Monitor `android_qr_create`, `android_qr_claim`, `android_qr_approve`, `android_qr_deny`, `android_qr_expire`, and `android_qr_exchange` audit outcomes without collecting QR secrets or exact payloads.

After deployment, verify readiness and request correlation:

```bash
curl -fsS -D /tmp/kestrel-health.headers https://kestrel.narumi.dev/api/backend/health
rg -i '^x-request-id:' /tmp/kestrel-health.headers
```

## Route assistant operations

See the [API contract](route-assistant-api.md), [user guide](web-cloud-guide.md#suggest-a-path-from-a-screenshot), and [source evidence](route-assistant-source-terms.md).

### Ingress and streaming

These are deployment requirements. They do not establish that a live ingress was configured or tested.

- Bound assistant JSON uploads to **4 MiB** at ingress. Allow **256 KiB** for route creation and updates so full-precision 1000-point paths remain saveable. Keep the application limits at both hops; ingress limits do not replace them.
- Do not treat per-process upload limits as distributed or native-memory quotas.
- Keep authenticated `GET /auth/session` available at the same Backend base URL. Do not bypass this preflight or log its Authorization header.
- Permit the **90-second** run and upload/setup overhead through every timeout hop. Forward NDJSON incrementally without response buffering or transformation. Preserve `Cache-Control: no-store, no-transform` and `X-Accel-Buffering: no`; the latter is a hint, not proof of proxy behavior.
- Propagate downstream abort to the Backend fetch and local worker. Test explicit Stop, dropped connections, timeout, and incomplete streams. Do not automatically retry POST after an ambiguous paid request.
- Keep Authorization in headers, not URLs. Remove request bodies, query strings, images/base64, prompts, geometry, conversion metadata, provider arguments, raw errors, and thinking from ingress, application, tracing, and telemetry logs. Collect only bounded status/error codes and operational metadata.

The repository contains no reverse-proxy configuration or evidence of deployed settings. Local fixtures cannot verify upload limits, streaming, timeouts, aborts, or log policies in production. With explicit authorization, the deployment owner must inspect and verify each proxy and edge hop.

### Process and recovery limits

Assistant limits apply per Backend process. Do not assume that adding replicas enforces fleet-wide limits. Restart clears the rate counters and recent run IDs and does not resume active runs.

Do not treat the inference worker as an operating-system sandbox. Its runtime limits are not a container memory quota or a guarantee about native allocations.

Before maintenance, stop new runs, abort active work, and clear unaccepted candidates and images. Keep drafts, routes, and personal AI connections.

- **Recovery:** The database does not store images, prompts, or proposals. Reloading or restarting cannot recover chat or background work. Only a manual Save persists approved geometry. Saved routes remain usable without AI.
- **Billing:** Stopping a run or terminating a worker does not guarantee that the provider stops processing, deletes data, or issues a refund. Charges and retention can continue after Stop, stream loss, disconnect, or restart. There is no automatic retry or resume and no guarantee of exactly-once billing. Never replay a lost request automatically.
- **Attribution:** Keep OSM image and application credit after Apply and Save, including Android's native attribution and credit for public and API consumers. Only OSM-based captures are enabled. Esri satellite capture stays disabled until the source or account owner obtains permission for transfer and derived output and resolves attribution. Kestrel does not require a provider approval step for an otherwise supported personal model.

### Local verification and external evidence

Use deterministic tiles, fake multimodal providers, and transient test state. Keep screenshots outside the repository.

1. Build the Backend with Node.js 22. From `backend/`, run `npm run test:ai:integration`.
2. Use `backend/test/route-assistant-browser.fixture.cjs` and `scripts/verify-route-assistant-browser.mjs` with Chrome DevTools for local checks only, not for deployment. Never expose fixture endpoints publicly or copy test authentication into production.
3. Run the required Backend validation, PNG, conversion, ownership, and run tests; Web lifecycle and proxy tests; fake-provider and browser fixtures; and all affected lint, typecheck, test, and build checks.

Cover size rejection based on actual body chunks, missing or invalid images, settings and authentication changes, stale generations, Save races, explicit Stop, no automatic retries, source credit, and protection against sensitive context leaks.

Local fixtures cannot verify live model quality, provider billing or retention, deployed ingress, or physical devices. Get separate owner authorization for source permissions, live inference or account changes, deployment or proxy inspection, and device checks. Record each as unverified until evidence exists. These checks do not block local coding or replace required fixtures. The plan owner records acceptance evidence. Do not mark the plan complete based on this guide.

## Logging

Set `KESTREL_LOG_LEVEL` with Compose or `LOG_LEVEL` when running the backend directly.

Read the stream locally by piping it through the pretty printer:

```bash
docker compose -f compose.yaml logs -f backend | npx pino-pretty
```

For local development, run `npm run start:pretty` from `backend/`. Keep `start` and `start:dev` unpiped so a crash preserves the Node process exit code for Compose.

### What may be logged

Limit request logs to method, path without query parameters, status, duration, request ID, and authenticated user/session IDs. Never include authorization headers, request bodies, query strings, credentials, refresh tokens, TOTP codes, or location payloads.

Keep username, IP address, and user agent in the audit database and out of the log stream. Do not log the blocked subject when rate limiting.

Use the request ID to correlate errors with request logs. Redaction is a safety net, not permission to log sensitive values.

## Local environment

Copy `.env.example` to the ignored `.env` file and restrict it before adding non-development values:

```bash
cp .env.example .env
chmod 600 .env
```

The defaults in `compose.dev.yaml` are only for local development. Never reuse its database password, access-token secret, or TOTP encryption key in production. To test QR login locally, set disposable values before starting the stack. From a second terminal, confirm `GET /auth/methods` reports `androidQrLogin.enabled=true`:

```bash
export KESTREL_PUBLIC_URL=http://localhost:3301
export AUTH_ANDROID_QR_LOGIN_SECRET="$(openssl rand -base64 32)"
just cloud-up
# In a second terminal:
curl -fsS http://localhost:3300/auth/methods
```

## Database backup and bounded restore check

Create a custom-format backup before schema migrations, credential-key migrations, or risky deploys. The command reads database values from `.env` through Compose and does not place the password in the archive name or process arguments:

```bash
umask 077
backup="kestrel-$(date -u +%Y%m%dT%H%M%SZ).dump"
docker compose --env-file .env -f compose.yaml exec -T postgres \
  sh -c 'pg_dump --format=custom --no-owner --no-acl --username="$POSTGRES_USER" --dbname="$POSTGRES_DB"' \
  > "$backup"
test -s "$backup"
docker compose --env-file .env -f compose.yaml exec -T postgres \
  pg_restore --list < "$backup" >/dev/null
```

A backup is not accepted until this bounded restore drill succeeds against an isolated database on the same PostgreSQL version. It does not alter the production database:

```bash
restore_db="kestrel_restore_check_$(date -u +%Y%m%d%H%M%S)"
docker compose --env-file .env -f compose.yaml exec -T postgres \
  sh -c 'createdb --username="$POSTGRES_USER" "$1"' sh "$restore_db"
docker compose --env-file .env -f compose.yaml exec -T postgres \
  sh -c 'pg_restore --exit-on-error --no-owner --no-acl --username="$POSTGRES_USER" --dbname="$1"' sh "$restore_db" \
  < "$backup"
docker compose --env-file .env -f compose.yaml exec -T postgres \
  sh -c 'psql --username="$POSTGRES_USER" --dbname="$1" --tuples-only --command="SELECT COUNT(*) FROM _prisma_migrations;"' sh "$restore_db"
docker compose --env-file .env -f compose.yaml exec -T postgres \
  sh -c 'dropdb --username="$POSTGRES_USER" "$1"' sh "$restore_db"
```

If any restore command fails, retain the archive, remove the isolated database with `dropdb --if-exists`, and investigate before deploying.

## Migration rollback and recovery

Prisma migrations have no automatic down migration. Before `prisma migrate deploy`, retain both a verified database backup and the previously deployed Git revision/image.

If a migration or application deploy fails:

1. Stop Web/backend traffic while keeping PostgreSQL available.
2. Capture a failure-time backup for diagnosis; do not overwrite the pre-deploy archive.
3. Restore the verified pre-deploy archive into an isolated database and confirm it opens.
4. Recreate the production database from that archive only after confirming the rollback data-loss window.
5. Deploy the previous known-good Git revision/images.
6. Run `/health`, login, library read, and sync smoke checks before reopening traffic.

Use `prisma migrate resolve --rolled-back <migration>` only for a failed migration whose database changes were manually reversed and reviewed. It is not a substitute for restoring a backup.

### Roll back Android QR login

1. Keep `AUTH_ANDROID_QR_LOGIN_SECRET` configured. Set the repository variable `AUTH_ANDROID_QR_LOGIN_CREATION_ENABLED=false` and deploy the current Backend.
2. Verify that `GET /auth/methods` reports `androidQrLogin.enabled=false`, authenticated creation returns `503`, and claim and exchange routes remain available.
3. Record when creation stopped. **Wait at least 25 minutes** from that time: up to five minutes for the last issued attempt plus 20 minutes for consumed-exchange recovery.
4. Only after this wait may you remove or rotate the secret and roll back the Web and Android entry points and Backend routes.

Do not delete completed Android sessions. Sessions created through QR login must remain refreshable and revocable like other sessions. The additive `android_login_attempts` table can stay until a later reviewed migration. If you must reverse the schema deployment, restore the verified backup instead of editing an applied migration.

## Release process

**Merging the managed Release PR authorizes publication and production deployment.** The tag starts `release.yml` and `deploy.yml` independently. Deployment can finish even if signing fails.

### Before enabling automation

1. Set the repository secret `PAT_TOKEN` to a repository-scoped token with **Contents: Read and write** and **Pull requests: Read and write**. Confirm these permissions on rotation. The default `GITHUB_TOKEN` does not reliably trigger CI for the generated PR or downstream tag workflows.
2. Confirm the repository permits Actions to create PRs. Reserve `changenote-release/main` for the bot, allow it to update that branch and create release tags, and require review and passing CI on `main`. Protect `v*` tags against unauthorized creation, changes and deletion. The bot does not approve or merge its own PR.
3. Confirm the [signing secrets](#android-release-signing), [private R8 storage](#android-release-crash-reports) and production prerequisites. In an authorized disposable repository, use a test key and stub deployment to verify event delivery, one tag, one signed APK, release notes and retries. Do not dispatch production workflows as a test.

### Prepare a release

1. Include [changenotes](../.changenote/README.md) with release-impacting changes. Use Node.js 22.23.4, npm 10.9.9, uv, Git, Bash, jq, `zip`, `unzip`, `gzip` and `sha256sum`. From a clean checkout run:

   ```sh
   scripts/resolve-release-metadata.sh --current
   uvx changenote@0.16.0 doctor
   uvx changenote@0.16.0 status
   node --test scripts/release.test.mjs
   ```

   Keep the CLI, Action SHA and npm versions compatible when updating the workflow.
2. Normal pushes to `main` let `release-pr.yml` create or update one Release PR. No pending notes means no new release. A manual **Release PR** run on `main` only refreshes the PR. To postpone the release, leave it open.
3. Review migrations, key requirements and any required user actions. Changenote does not infer notes from history.
4. Review the generated `CHANGELOG.md`, removed notes and bump. Check that `appVersionName`, both workspace versions and both entries in the root lockfile match. Expect one increment of `appVersionCode`, even for Web-only releases. To correct the PR, change the source notes on `main`, not the generated files on the bot branch.
5. Confirm the exact revision, required CI, signing, backups and production readiness before approving and merging. The Action verifies the managed merge and metadata before pushing one `vX.Y.Z` tag. Check both runs for that tag and confirm the GitHub Release contains the reviewed notes and `kestrel-X.Y.Z-release.apk`. Finish both paths before merging another Release PR.

### Recover a release

- **No tag:** inspect the workflow log, managed PR, current commit and remote tags. After approval, rerun the original eligible push if its verified merge is still the latest release. A manual PR refresh cannot publish it. To stop automation, disable **Release PR** and cancel outstanding runs. Never enable two tag writers.
- **Tag exists:** verify its commit and check the GitHub Release, APK and production deployment independently. Do not move the tag or re-run deployment to fix an APK. If no release exists, after approval run **Release** from `main` with that existing Changenote tag. It rebuilds from the tag and does not change the version. Pre-migration tags lack the managed changelog and are not eligible.
- **Partial or conflicting release:** an existing published release with matching title, notes and APK SHA-256 needs no changes. Drafts, missing assets, changed bytes or mismatched metadata stop publication. Inspect the original workflow artifact, signing certificate, digest and changelog. Obtain explicit approval before manually completing missing work using the verified original artifact. Do not overwrite an asset or reuse a version code. Correct a published defect in a new version.
- **Deployment failure:** follow [Migration rollback and recovery](#migration-rollback-and-recovery). Retrying a release cannot roll back server or database changes.

## Android release signing

Release signing uses one long-lived upload keystore. Back up the keystore and alias/password recovery material in separate encrypted offline locations; losing it prevents future GitHub releases from updating installed copies.

Configure the [workflow signing secrets](../.github/workflows/release.yml) separately from the [private R8 storage token](#android-release-crash-reports).

For a local signed build, point Gradle at the same keystore without committing credentials:

```bash
export KESTREL_RELEASE_KEYSTORE_PATH="$HOME/.config/kestrel/release.jks"
export KESTREL_RELEASE_STORE_PASSWORD="$(security find-generic-password -w -s dev.narumi.kestrel.release-store)"
export KESTREL_RELEASE_KEY_ALIAS="kestrel-release"
export KESTREL_RELEASE_KEY_PASSWORD="$(security find-generic-password -w -s dev.narumi.kestrel.release-key)"
just release
apksigner="$(find "$HOME/Library/Android/sdk/build-tools" -type f -name apksigner | sort -V | tail -1)"
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  "$apksigner" verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk
```

When the certificate changes, update `web/public/.well-known/assetlinks.json` with the SHA-256 certificate fingerprint and verify the deployed file before releasing.

### Android release crash reports

A crash report needs the mapping from the **same build** as the installed APK. A rebuild of the same tag is not a substitute.

Before merging the first Release PR with R8:

1. Under the same GitHub owner, prepare a dedicated private, non-fork repository. Restrict access to release and crash report maintainers. Create a release there with the tag `android-r8` that accepts new assets. Keep this repository private and back it up. Never put mappings in this project's Git history, Actions artifacts or public releases.
2. In Kestrel, set the Actions variable `ANDROID_MAPPING_REPOSITORY` to that repository name only, without the owner. Set the Actions secret `ANDROID_MAPPING_TOKEN` to a fine-grained token with **Contents: Read and write** only for that private repository. Do not reuse the signing credentials or `PAT_TOKEN`.
3. In an authorized disposable setup, test a tag and a retry. Verify that the private asset downloads and that denied access stops both public uploads. Do not test with a production tag.

Verify private retention before publishing the APK. The private file name is `<tag>-<versionCode>-<sourceCommit>-<apkSHA256>-<runID>-<attempt>.txt.gz`. Retries keep separate copies. Only a manual retry with a D8 marker and no mapping can skip retention.

If verification fails, correct the configuration or storage problem and follow [Recover a release](#recover-a-release). Do not bypass the check or reuse a previous mapping. Deployment runs independently.

For local builds, save the mapping privately with the APK digest, version code, and source commit before building again. Decompress downloaded mappings to `mapping.txt` in a private directory.

To decode a stack trace, select the mapping by APK SHA-256 and verify the map ID if the trace includes one. Redact account data, locations and secrets from the trace. With Android SDK Command-line Tools installed, run this in the private directory containing the matching mapping and redacted trace:

```sh
"$ANDROID_HOME/cmdline-tools/latest/bin/retrace" mapping.txt trace.txt
```

Keep the decoded trace private. If the matching file is missing, report the trace as unresolved.
