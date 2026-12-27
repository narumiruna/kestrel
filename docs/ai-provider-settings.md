# AI provider settings

## User setup

1. Select **Auth method**: API key/token or provider account login.
2. Search **Provider** by name or ID.
3. Select **Model** by operation and ID.
4. Select an advertised **Thinking level**, then save the defaults. The selection prompt is not a level. Image/classifier operations have no thinking control.

Kestrel does not require a live verification or provider-policy review before the user can try a method. A provider can still reject the account, registration, scope, region, or request. Kestrel does not claim provider approval or account entitlement.

Users supply credentials and pay their own provider charges. Saving a key does not test it, check a balance, or send a paid request. Server operators can decrypt saved credentials. Never enter a provider password in Kestrel.

## Account login

Click **Connect provider account**. Starting provider sign-in can create provider keys or enable model access after approval. The consent notice applies to built-in flows such as Copilot model enablement and Meta API-key creation. Kestrel does not perform those changes as an availability test.

| Provider | Web interaction |
| --- | --- |
| OpenRouter | Hosted state/PKCE callback when a valid public HTTPS origin exists. Otherwise, open the headless PKCE page and paste the displayed code. |
| OpenAI | Open the dynamic-registration page. Paste the full final `http://127.0.0.1:1455/auth/callback` URL into Kestrel. Kestrel does not run a localhost listener. |
| Anthropic | Open the built-in copy-code flow and submit the displayed code. |
| OpenAI Codex, Kimi Code, Meta, Radius, xAI | Open the device-authorization link and enter the displayed device code. Kestrel polls the provider. |
| GitHub Copilot | Use the public GitHub device-code flow. Arbitrary Enterprise hosts are not accepted. |

Device codes, provider instructions, progress, and prompts appear in Account. Kestrel does not copy manual responses to browser storage or substitute another account, provider, model, or billing source.

Each job expires after five minutes. Cancelling, signing out, replacing a connection, or disconnecting prevents a late result from saving credentials. Restart login after a Backend interruption; Kestrel does not replay an exchange whose result may have been lost.

## HTTP contract

Paths in the [settings routes](../backend/src/ai/ai-settings.routes.ts) are relative to the Backend mount. Web uses `/api/backend`. Session authentication is required except for the public hosted OpenRouter callback. See the [client response types](../web/lib/ai.ts). Responses must not expose saved credentials, prompt answers, or raw provider errors.

Use `GET /ai/catalog` for methods, configuration fields, models, and thinking levels. `PUT /ai/settings` takes `{ generation, selection }`; `selection` may be null. Model identity includes operation type: an identical chat/image/classifier ID is not interchangeable. Chat thinking must equal an advertised level. Image/classifier thinking must be null.

For `/ai/connections/:providerId`, POST takes `{ apiKey, config, expectedGeneration }` and DELETE takes `{ expectedGeneration }`. A normal OAuth refresh does not increment the connection generation; callers must not treat `refreshing: true` as a replacement or disconnect. Terminal refresh failure remains `reconnect_required` with `refreshing: false`.

Settings `generation` protects defaults only. For `expectedGeneration`, use the provider's `connectionGenerations[providerId]` from `GET /ai/settings`, defaulting to zero only if no row exists. Disconnected tombstones retain their generations. Stale writes return `AI_CONFIGURATION_CHANGED` (409). Reload before another user-directed write.

Start login with `POST /ai/authorizations/:providerId`. Poll `GET /ai/authorizations/:id` from the original session. Send `{ promptId, value }` once to `POST /ai/authorizations/:id/respond` for the current prompt. Use `DELETE /ai/authorizations/:id` to cancel.

Only hosted OpenRouter returns a top-level `authorizationUrl`. Its callback redirects to Account with the attempt ID, not the code. Use `POST /ai/authorizations/:id/complete` for `code_received`. Repeated completion succeeds only while the saved connection generation is current.

Hosted OpenRouter success always requires matching state. OpenRouter omits state on denial. A bounded error-only callback can only fail an unexpired pending attempt for an active owning session. Supplied state must still match. Mixed error/code input is rejected. Knowledge of a pending callback URL permits denial of that attempt, not authorization, code exchange, or a saved-connection change.

## Keys and provider configuration

Set a separate `ENCRYPTION_KEY` to exactly 64 hexadecimal characters (32 bytes). Do not reuse TOTP or OIDC keys. Missing encryption disables credential methods; it is not a provider verification gate. A wrong key fails decryption closed. Metadata listing and local disconnect do not require decryption.

For a new installation, generate the key with `openssl rand -hex 32`. Set it in the Backend environment or Compose `.env` file. For GitHub Actions deployment, store it as the `ENCRYPTION_KEY` repository secret. When upgrading an existing deployment, use the current AI credential key value under the new variable name. This rename does not rotate the key or change stored ciphertext. Keep the key in a secret manager.

API keys must be nonempty, at most 8192 characters, with no whitespace/control characters or leading `!`/`$`. Supply literal keys, not commands, URLs, environment variable names, files, or workload identities. Use only the provider's [allowed configuration fields and formats](../backend/src/ai/ai-catalog.ts). Azure `deploymentMap` uses comma-separated `model=deployment` pairs. Amazon Bedrock requires a bearer token, not a host AWS profile or credential chain.

When rotating keys, preserve the [additional authenticated data (AAD)](../backend/src/ai/ai-secret-box.ts) exactly: `["kestrel-ai-v1", userId, providerId, purpose]`. Purposes are `credential`, `verifier:<attemptId>` (PKCE verifier or bridged interaction), and `code:<attemptId>` (hosted code or bridged response).

A lost rotating-refresh response requires reconnect; no ambient credential is selected. Check the full SDK request path for inherited credentials and endpoint overrides when changing inference. Keep provider output out of logs.

Apply the [login heartbeat migration](../backend/prisma/migrations/20261022200000_ai_login_heartbeat/migration.sql) through the normal authorized deployment procedure.

Disconnect does not revoke upstream credentials or billing. For OpenRouter, revoke the issued key at `https://openrouter.ai/keys`. Use each other provider's key/security dashboard as needed. An interrupted exchange can require upstream cleanup if a key was issued but not saved.

## Authorized maintenance and rollback

Key rotation, database changes, and recovery require separate authorization. Stop all AI jobs first. Keep the old key in a secret manager, not the database or backups. Rewrap retained ciphertext with the same AAD using a reviewed offline transaction. Preserve generations/tombstones and never restore cancelled attempts or disconnected credentials. Switch all Backend instances together, then check decryption and isolation before reopening traffic. A lost old key cannot recover ciphertext; disconnect and reconnect instead.

Application rollback can retain additive columns. Stop pending work and remove entry points before rollback. Prisma has no automatic down migration. Never restore credentials from an old cache to recover access.

## Local verification

Node.js 22 checks passed: Backend lint, 418 unit tests, 21 HTTP e2e tests, typecheck/build, Prisma validation/generation, and the offline production fixture. With pi-ai 1.4.0, the fixture confirmed all 41 API-key and nine OAuth interfaces were enabled, plus all 42 providers and 1,713 model operations, with zero provider calls. It started real source-based and compiled workers and checked provider-adapter loading separately from native worker startup failures. Web formatting/lint, 193 tests, typecheck/build, and all 18 locale catalogs passed.

Chrome DevTools checks passed 29 assertions at 1440×900 light against real AI HTTP routes, session authentication, encryption, and the login bridge, with a Prisma double and dummy provider transports. They cover device/manual input, enabled methods, cancellation, safe failure, connection metadata recovery, and existing Security state. No provider page was visited or external browser request made. Captures are outside Git.

## Verification limits

Tests use dummy providers, tokens, and accounts. No agent-operated live login, key validation, inference, migration application, deployment, or provider account change is performed. Real PostgreSQL locking/contention and provider availability are not proven by protocol doubles. Those limits are reported; they do not disable registry methods. Provider terms still apply to the user's use.

The baseline had 24 npm audit advisories (20 moderate/four high) in unchanged dependencies. This follow-up does not upgrade dependencies or hide audit findings. Browser captures stay outside Git. Use Chrome DevTools, not Playwright.
