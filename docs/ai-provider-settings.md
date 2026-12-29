# AI provider settings

## User setup

Use your own credentials. You pay the provider's charges, and server operators can decrypt saved credentials. **Never enter your provider password in Kestrel.**

1. Select an **Auth method**: API key/token or provider account login.
2. Search **Provider** by name or ID.
3. Select **Model** by operation and ID.
4. For chat, select an advertised **Thinking level**. The selection prompt is not a level. Image and classifier operations have no thinking control.
5. Save the defaults.

Saving a key does not test it, check your balance, or send a paid request. Kestrel does not require live verification or a policy review before you try a method. Availability does not imply provider approval or account entitlement. The provider can still reject your account, registration, scope, region, or request.

## Account login

Click **Connect provider account**. Review the consent notice: after approval, sign-in can create provider keys or enable model access. Examples include Meta API-key creation and Copilot model enablement. Kestrel does not make these changes to test availability.

| Provider | Web interaction |
| --- | --- |
| OpenRouter | Hosted state/PKCE callback when a valid public HTTPS origin exists. Otherwise, open the headless PKCE page and paste the displayed code. |
| OpenAI | Open the dynamic-registration page. Paste the full final `http://127.0.0.1:1455/auth/callback` URL into Kestrel. Kestrel does not run a localhost listener. |
| Anthropic | Open the built-in copy-code flow and submit the displayed code. |
| OpenAI Codex, Kimi Code, Meta, Radius, xAI | Open the device-authorization link and enter the displayed device code. Kestrel polls the provider. |
| GitHub Copilot | Use the public GitHub device-code flow. Arbitrary Enterprise hosts are not accepted. |

Account shows device codes, instructions, progress, and prompts. Kestrel does not copy manual responses to browser storage or substitute a different account, provider, model, or billing source.

Each login attempt expires after five minutes. If you cancel, sign out, replace a connection, or disconnect, a late result cannot save credentials. Restart login after a Backend interruption. Kestrel does not replay an exchange if the result might have been lost.

## HTTP contract

Paths in the [settings routes](../backend/src/ai/ai-settings.routes.ts) are relative to the Backend mount. Web uses `/api/backend`. Session authentication is required except for the public hosted OpenRouter callback. See the [client response types](../web/lib/ai.ts). Responses must not expose saved credentials, prompt answers, or raw provider errors.

### Defaults and connections

Use `GET /ai/catalog` to find methods, configuration fields, models, and thinking levels. A model ID is specific to its operation: identical IDs for chat, image, and classifier operations are not interchangeable. Chat requires an advertised thinking level. For image and classifier operations, thinking must be null.

Use the generation from `GET /ai/settings` for the resource you are changing:

- **Defaults:** Send `{ generation, selection }` to `PUT /ai/settings`. `selection` can be null. The settings `generation` protects defaults only.
- **Connections:** For `/ai/connections/:providerId`, POST takes `{ apiKey, config, expectedGeneration }` and DELETE takes `{ expectedGeneration }`. Use `connectionGenerations[providerId]` as `expectedGeneration`. Default to zero only if no row exists. Disconnected tombstones retain their generations.

Stale writes return `AI_CONFIGURATION_CHANGED` (409). Reload before another user-directed write. A normal OAuth refresh does not increment the connection generation. Do not interpret `refreshing: true` as replacement or disconnection. Terminal refresh failure returns `reconnect_required` with `refreshing: false`.

### Login attempts

1. Start login with `POST /ai/authorizations/:providerId`.
2. Poll `GET /ai/authorizations/:id` from the original session.
3. For the current prompt, send `{ promptId, value }` once to `POST /ai/authorizations/:id/respond`.

To cancel, use `DELETE /ai/authorizations/:id`.

Only hosted OpenRouter returns a top-level `authorizationUrl`. Its callback redirects to Account with the attempt ID, not the code. For `code_received`, use `POST /ai/authorizations/:id/complete`. Repeated completion succeeds only while the saved connection generation is current.

Hosted OpenRouter success always requires matching state. OpenRouter omits state on denial. A bounded error-only callback can only fail an unexpired pending attempt for an active owning session. Supplied state must still match. Mixed error/code input is rejected. Knowledge of a pending callback URL permits denial of that attempt, not authorization, code exchange, or a saved-connection change.

## Keys and provider configuration

Use a dedicated `ENCRYPTION_KEY` of exactly 64 hexadecimal characters (32 bytes). Do not reuse TOTP or OIDC keys. Keep the key in a secret manager.

- **New installation:** Generate the key with `openssl rand -hex 32`.
- **Upgrade:** Set the new variable to the existing AI credential key. Renaming the variable does not rotate the key or change stored ciphertext.

Set the key in the Backend environment or Compose `.env` file. For GitHub Actions deployments, use the `ENCRYPTION_KEY` repository secret.

Without the key, Kestrel disables credential methods. This requirement does not verify the provider. With the wrong key, decryption fails closed. Listing metadata and disconnecting locally do not require decryption.

API keys must be nonempty, at most 8192 characters, with no whitespace/control characters or leading `!`/`$`. Supply literal keys, not commands, URLs, environment variable names, files, or workload identities. Use only the provider's [allowed configuration fields and formats](../backend/src/ai/ai-catalog.ts). Azure `deploymentMap` uses comma-separated `model=deployment` pairs. Amazon Bedrock requires a bearer token, not a host AWS profile or credential chain.

If a rotating refresh response is lost, reconnect. Kestrel does not select ambient credentials. When changing inference, check the entire SDK request path for inherited credentials and endpoint overrides. Keep provider output out of logs.

Apply the [login heartbeat migration](../backend/prisma/migrations/20261022200000_ai_login_heartbeat/migration.sql) through the normal authorized deployment procedure.

Disconnect does not revoke upstream credentials or billing. For OpenRouter, revoke the issued key at `https://openrouter.ai/keys`. Use each other provider's key/security dashboard as needed. An interrupted exchange can require upstream cleanup if a key was issued but not saved.

## Authorized maintenance and rollback

Key rotation, database changes, and recovery require separate authorization. Stop all AI jobs first.

To rotate the key:

1. Keep the old key in a secret manager, not in the database or backups. If you lose it, you cannot recover the ciphertext. Disconnect and reconnect instead.
2. Rewrap retained ciphertext in a reviewed offline transaction. Preserve generations and tombstones. Never restore cancelled attempts or disconnected credentials.
   Keep the [additional authenticated data (AAD)](../backend/src/ai/ai-secret-box.ts) exactly: `["kestrel-ai-v1", userId, providerId, purpose]`. Purposes are `credential`, `verifier:<attemptId>` (PKCE verifier or bridged interaction), and `code:<attemptId>` (hosted code or bridged response).
3. Switch all Backend instances together. Verify decryption and isolation before reopening traffic.

Application rollback can retain additive columns. Stop pending work and remove entry points before rollback. Prisma has no automatic down migration. Never restore credentials from an old cache to recover access.

## Local verification

Node.js 22 checks passed: Backend lint, 418 unit tests, 21 HTTP e2e tests, typecheck/build, Prisma validation/generation, and the offline production fixture. With pi-ai 1.4.0, the fixture confirmed all 41 API-key and nine OAuth interfaces were enabled, plus all 42 providers and 1,713 model operations, with zero provider calls. It started real source-based and compiled workers and checked provider-adapter loading separately from native worker startup failures. Web formatting/lint, 193 tests, typecheck/build, and all 18 locale catalogs passed.

Chrome DevTools checks passed 29 assertions at 1440×900 light against real AI HTTP routes, session authentication, encryption, and the login bridge, with a Prisma double and dummy provider transports. They cover device/manual input, enabled methods, cancellation, safe failure, connection metadata recovery, and existing Security state. No provider page was visited or external browser request made. Captures are outside Git.

## Verification limits

Tests use dummy providers, tokens, and accounts. Agents do not log in to live services, validate real keys, run live inference, apply migrations, deploy, or change provider accounts during these tests. Test doubles cannot confirm provider availability or verify locking and contention in PostgreSQL. These limits do not disable registry methods. Provider terms still apply.

The baseline had 24 npm audit advisories (20 moderate, four high) in unchanged dependencies. This follow-up does not upgrade dependencies or hide findings. Use Chrome DevTools, not Playwright, and keep captures outside Git.
