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

Review the consent notice: after approval, sign-in can create provider keys or enable model access. Examples include Meta API-key creation and Copilot model enablement. Kestrel does not make these changes to test availability.

| Provider | Web interaction |
| --- | --- |
| OpenRouter | If Kestrel has a public HTTPS origin, sign in and return to Kestrel. Otherwise, open the sign-in page and paste the displayed code. |
| OpenAI | Open the dynamic-registration page. Paste the full final `http://127.0.0.1:1455/auth/callback` URL into Kestrel. Kestrel does not run a localhost listener. |
| Anthropic | Open the built-in copy-code flow and submit the displayed code. |
| OpenAI Codex, Kimi Code, Meta, Radius, xAI | Open the device-authorization link and enter the displayed device code. |
| GitHub Copilot | Use the public GitHub device-code flow. Arbitrary Enterprise hosts are not accepted. |

Kestrel does not copy manual responses to browser storage or substitute a different account, provider, model, or billing source.

Each login attempt expires after five minutes. Restart sign-in after a Backend interruption.

## Keys and provider configuration

Use a dedicated `ENCRYPTION_KEY` of exactly 64 hexadecimal characters (32 bytes). Do not reuse TOTP or OIDC keys. Keep the key in a secret manager.

- **New installation:** Generate the key with `openssl rand -hex 32`.
- **Upgrade:** Set the new variable to the existing AI credential key. Renaming the variable does not rotate the key or change stored ciphertext.

Set the key in the Backend environment or Compose `.env` file. For GitHub Actions deployments, use the `ENCRYPTION_KEY` repository secret.

Without the key, Kestrel disables credential methods. With the wrong key, decryption fails. You can still view connection details and disconnect.

Supply literal keys, not commands, URLs, environment variable names, files, or workload identities. Amazon Bedrock requires a bearer token, not a host AWS profile or credential chain.

If a rotating refresh response is lost, reconnect. Keep provider output out of logs.

Disconnect does not revoke upstream credentials or billing. For OpenRouter, revoke the issued key at `https://openrouter.ai/keys`. Use each other provider's key/security dashboard as needed. An interrupted exchange can require upstream cleanup if a key was issued but not saved.

## Authorized maintenance and rollback

Key rotation, database changes, and recovery require separate authorization. Stop all AI jobs first.

To rotate the key:

1. Keep the old key in a secret manager, not in the database or backups. If you lose it, you cannot recover the ciphertext. Disconnect and reconnect instead.
2. Rewrap retained ciphertext in a reviewed offline transaction. Preserve generations and tombstones. Never restore cancelled attempts or disconnected credentials.
   Preserve the additional authenticated data (AAD) exactly, including each record's original purpose. This applies to stored credentials, hosted login secrets, and bridged interactions and responses.
3. Switch all Backend instances together. Verify decryption and isolation before reopening traffic.

Application rollback can retain additive columns. Stop pending work and remove entry points before rollback. Prisma has no automatic down migration. Never restore credentials from an old cache to recover access.
