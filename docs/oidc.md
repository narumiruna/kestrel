# OpenID Connect sign-in

Kestrel supports one optional, standards-based OpenID Connect (OIDC) provider for Web and Android. It is not tied to Pocket ID: compatible providers include Pocket ID, Authentik, Keycloak, and Authelia. Local username/password, TOTP, and recovery-code login remain available whether OIDC is enabled or not.

## Provider requirements

Create a confidential OIDC client with:

- Authorization Code flow.
- PKCE with the `S256` challenge method.
- `openid profile` scopes.
- A signed ID token containing `sub`; first-time Kestrel provisioning also needs a valid `preferred_username` claim.
- `client_secret_basic` or `client_secret_post` token endpoint authentication advertised through discovery. If discovery omits the metadata, Kestrel uses the OIDC default, `client_secret_basic`.
- The exact redirect URI derived from `KESTREL_PUBLIC_URL`, for example `https://kestrel.example.com/api/backend/auth/oidc/callback`.

Provider-specific access policy, groups, and passkey requirements remain configured at the identity provider.

### Pocket ID example

Create a confidential client, enable PKCE, keep **Public Client** disabled, allow `openid profile`, and register the Kestrel backend redirect URI. Copy its issuer URL, client ID, and client secret into the generic `AUTH_OIDC_*` settings below.

### Authentik example

Create an OAuth2/OpenID Provider and Application using Authorization Code flow. Register the Kestrel backend redirect URI, select a signing key, and ensure the selected scopes expose `openid`, `profile`, `sub`, and `preferred_username`. Use the provider's OpenID Configuration URL to determine the issuer value.

## Backend configuration

OIDC is enabled only when all required values below are non-empty and valid. `AUTH_OIDC_DISPLAY_NAME` is optional and defaults to `OpenID Connect`.

```dotenv
KESTREL_PUBLIC_URL=https://kestrel.example.com
AUTH_OIDC_ISSUER=https://id.example.com
AUTH_OIDC_CLIENT_ID=<client-id>
AUTH_OIDC_CLIENT_SECRET=<client-secret>
AUTH_OIDC_DISPLAY_NAME=Authentik
AUTH_OIDC_FLOW_ENCRYPTION_KEY=<32-byte-base64-or-64-character-hex-key>
```

Generate the flow-encryption key separately from every other application key:

```bash
openssl rand -base64 32
```

Copy client IDs and secrets exactly, including special characters and any leading or trailing whitespace. For GitHub Actions, store `AUTH_OIDC_CLIENT_SECRET` and `AUTH_OIDC_FLOW_ENCRYPTION_KEY` as repository secrets. Set the other values in the example as repository variables.

Set `KESTREL_PUBLIC_URL` to the public origin only, without a path, query, or fragment.

- **Production:** Use HTTPS for both provider and public URLs.
- **Local integration tests outside `NODE_ENV=production`:** The provider URL can use HTTP. The public URL can use HTTP only on `localhost`, `127.0.0.1`, or `[::1]` so browser Web Crypto remains available.

Production ingress must apply a per-source rate limit to `POST /auth/oidc/start` and `GET /auth/oidc/callback` before requests reach Kestrel. Use only the ingress connection address or an address header that the ingress overwrites; never trust a client-supplied forwarding header. Kestrel's global limits on database writes and storage do not replace per-source limits.

## Android App Link

Before enabling Android OIDC, configure the callback `${KESTREL_PUBLIC_URL}/login/oidc/android` as an HTTPS App Link claimed by the Android build. Do not use a custom scheme.

1. Match the scheme, host, and path exactly in the app manifest.
2. Include only deployment-owned hosts in `android:autoVerify` filters. Leave third-party links such as Google Maps unverified so Android 10–11 can verify the callback host independently.
3. Serve `/.well-known/assetlinks.json` on the callback host for the app's package and signing certificate.

If a self-hosted fork changes the domain or application ID, update the manifest callback constants and publish your own Digital Asset Links file before enabling Android OIDC.

## Account behavior

Kestrel identifies an OIDC account only by the verified `(issuer, sub)` pair. It never links accounts by username or email.

- **First login:** Kestrel creates an account using `preferred_username`. The username must be 3–64 characters long and contain only letters, numbers, dots, underscores, or hyphens. If the name is taken, login fails instead of merging accounts.
- **Linked identity:** Kestrel requires and validates `preferred_username` only for first-time provisioning. A linked identity can sign in even if the provider later omits the claim.

To link the configured provider to an existing password-backed account, go to **Web → Account → Security → Sign-in methods**. Start with your current Kestrel password and finish in the same active browser session. Kestrel attaches the verified identity without changing your username or creating a new session.

Linking fails if the identity belongs to another Kestrel account or your account already has a different identity for the same issuer. Android does not currently support linking or unlinking accounts.

Provider tokens stay in the backend and are not persisted. Web and Android receive the same Kestrel access and rotating refresh tokens as local login. OIDC-only accounts can sign out and revoke their current session, but password-protected step-up operations remain unavailable because provider reauthentication is not implemented.

## Security flow

The backend verifies the discovery issuer and the signed ID token for the configured client and the current sign-in attempt. It rejects provider endpoint redirects so credentials never go to an unvalidated redirect target.

Authorization starts are stateless. Authenticated, encrypted state protects the PKCE verifier and binds the attempt to the client. The backend claims that state before contacting the provider so replaying an in-progress callback cannot trigger a second token request.

Transient discovery or signing-key failures are safe to retry before code redemption. Once a token request might have reached the provider, the one-time code may already be consumed. Retries after signing-key rotation, UserInfo failures, or storage errors must not resubmit the code.

The backend redirects to fixed client callbacks derived from `KESTREL_PUBLIC_URL` with a short-lived, one-time Kestrel exchange ticket in the URL fragment. The ticket is bound to the initiating client's nonce and consumed atomically. Provider tokens and Kestrel session tokens never appear in callback URLs.

- **Lost redirect:** A completed callback can reproduce the redirect while the ticket is valid, even if the original authorization state has expired.
- **Lost exchange response:** For 20 minutes after a successful exchange, the same ticket and nonce can recover the session even after refresh-token rotation. A retry must not create a second session or revoke one already saved by another callback.
- **Client storage:** If Web cannot save the ticket, it keeps the fragment for reload. Android keeps the ticket private and binds the exchange to the original attempt and server. Signing out on Android clears the pending attempt so a stale ticket cannot restore the session. If that step fails, local session cleanup must still proceed.
