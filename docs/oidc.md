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

`KESTREL_PUBLIC_URL` must contain only the public origin, without a path, query, or fragment.

Production requires HTTPS. Outside `NODE_ENV=production`, HTTP provider and public URLs are accepted for local integration testing; the public URL may use HTTP only on `localhost`, `127.0.0.1`, or `[::1]` so browser Web Crypto remains available.

For GitHub Actions deployment, store `AUTH_OIDC_CLIENT_SECRET` and `AUTH_OIDC_FLOW_ENCRYPTION_KEY` as repository secrets. Set the other values in the configuration example as repository variables.

Copy client IDs and secrets exactly, including special characters and any leading or trailing whitespace.

Production ingress must apply a per-source rate limit to `POST /auth/oidc/start` and `GET /auth/oidc/callback` before requests reach Kestrel. Use only the ingress connection address or an address header that the ingress overwrites; never trust a client-supplied forwarding header. Kestrel's global limits on database writes and storage do not replace per-source limits.

## Android App Link

The derived `${KESTREL_PUBLIC_URL}/login/oidc/android` callback must be an HTTPS App Link claimed by the Android build, not a custom scheme. Its scheme, host, and path must exactly match the app manifest, and that host must serve `/.well-known/assetlinks.json` for the app's package and signing certificate. Only deployment-owned hosts belong in `android:autoVerify` filters; third-party candidate links such as Google Maps must remain unverified so Android 10–11 can verify the callback host independently. A self-hosted fork using another domain or application ID must change the manifest callback constants and publish its own Digital Asset Links file before enabling Android OIDC.

## Account behavior

Kestrel identifies an OIDC account only by the verified `(issuer, sub)` pair. On first login it creates a new Kestrel account using `preferred_username`. The claim is required and validated only for first-time provisioning; an already-linked identity can still sign in if the provider later omits it. Kestrel never links by mutable username or email.

The username must be 3–64 characters and contain only letters, numbers, dots, underscores, or hyphens. If it already belongs to another Kestrel account, login fails instead of merging accounts.

An existing password-backed account can link the configured provider from **Web → Account → Security → Sign-in methods**. Starting the link requires the current Kestrel password, and completion requires the same still-active browser session that initiated it. Kestrel then attaches the provider's verified `(issuer, sub)` identity to the current account without changing the username or creating a new session. Linking fails if that identity belongs to another Kestrel account or if this account already has a different identity for the configured issuer. Android account linking and unlinking are not currently available.

Provider tokens stay in the backend and are not persisted. Web and Android receive the same Kestrel access and rotating refresh tokens as local login. OIDC-only accounts can sign out and revoke their current session, but password-protected step-up operations remain unavailable because provider reauthentication is not implemented.

## Security flow

The backend verifies the discovery issuer and the signed ID token for the configured client and the current sign-in attempt. It rejects provider endpoint redirects so credentials never go to an unvalidated redirect target.

Authorization starts are stateless. Authenticated, encrypted state protects the PKCE verifier and binds the attempt to the client. The backend claims that state before contacting the provider so replaying an in-progress callback cannot trigger a second token request.

Transient discovery or signing-key failures are safe to retry before code redemption. Once a token request might have reached the provider, the one-time code may already be consumed. Retries after signing-key rotation, UserInfo failures, or storage errors must not resubmit the code.

The backend redirects to fixed client callbacks derived from `KESTREL_PUBLIC_URL` with a short-lived, one-time Kestrel exchange ticket in the URL fragment. The ticket is bound to the initiating client's nonce and consumed atomically. Provider tokens and Kestrel session tokens never appear in callback URLs.

If the redirect is lost, a completed callback can reproduce it while the ticket remains valid, even after the original authorization state expires. For 20 minutes after a successful exchange, the same ticket and nonce can recover the session even after refresh-token rotation. A retry must not create a second session or revoke one already saved by another callback.

Web keeps the fragment available for reload if it cannot save the ticket. Android keeps the ticket private and binds the exchange to the original attempt and server. Android logout clears the pending attempt so a stale ticket cannot restore the session. Failure to clear the attempt must not prevent local session cleanup.
