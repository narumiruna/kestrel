<!-- Generated from docs/device-session-security.md by scripts/generate-public-docs.mjs. Do not edit. -->

# Device and session security

This document defines the trust boundaries and revocation behavior for Kestrel account sessions, Android device registration, playback-state reporting, and Web remote control.

## Security goals

- Every session/device management operation is scoped to the authenticated user.
- Access tokens identify both a user (`sub`) and server-side session (`sid`); the session remains the authorization source of truth.
- Revoking a session immediately blocks subsequent guarded API requests, even if its access token has not expired.
- Revoking an Android device also revokes the session that last registered it and prevents new remote commands or state reports from that session.
- Device IDs and client device IDs are identifiers, not credentials.
- Responses never expose access tokens, refresh-token hashes, or Android `clientDeviceId` values.

## Trust boundaries

### Web and Android clients

Clients may hold access/refresh tokens and submit user-controlled labels, user agents, IP-derived request metadata, device IDs, and client device IDs. The backend validates ownership independently for every operation. Android is responsible for enforcing local mock-location permission and reporting whether command application succeeded.

### Backend

The request body cannot choose the registering session. Session, device, and queued-command revocation must stay consistent.

## Step-up authentication

The following sensitive actions require the current account password:

- revoke a different session;
- revoke all sessions except the current one;
- revoke an Android device.

Revoking the current session, including sign-out, does not require password re-entry. Do not apply the new-password length rule to step-up: the development-only `admin` account must still work.

A stolen active session alone therefore cannot silently evict other sessions or devices without the account password. This phase does not add TOTP re-prompting.

## Session management

`GET /auth/sessions` lists the caller's active sessions. Treat `lastUsedAt` as a coarse login/refresh signal, not per-request tracking. No location inference is performed.

Revocation endpoints:

- `POST /auth/session/revoke` — backward-compatible current-session logout.
- `POST /auth/sessions/:sessionId/revoke` — target session; `currentPassword` is required unless the target is current.
- `POST /auth/sessions/revoke-others` — preserves the current session and revokes the other active sessions; requires `currentPassword`.

Foreign/missing session IDs return a non-enumerating not-found response. Repeated revocation is idempotent for an owned record.

## Device registration and revocation

See the [Remote Control API](remote-control-api.md) for registration, revocation, and playback-state requests.

Revocation is not a permanent hardware denylist. The user may sign in again on that Android installation and re-register its stable client ID. The revoked session cannot reactivate the device.

Older device rows have nullable session linkage. They become linked the next time Android registers. Revoking such an older unlinked device still disables it and expires queued commands, but cannot revoke a session that was never recorded.

## Playback-state reporting

Android reports coarse playback state only while remote control is enabled, the user is signed in, and either the app is in the foreground or the location service is active. Reporting follows state transitions and polling heartbeats, not movement ticks.

## Remote-command cancellation boundary

Revocation prevents command creation and delivery after the revocation transaction and expires commands still in `QUEUED` state.

A `DELIVERED` command may already be executing on Android. Revocation cannot recall it, guarantee a remote undo, or guarantee a final ACK because the linked session may become invalid before ACK. Delivered commands retain the existing ACK-timeout behavior and eventually become `EXPIRED` if no result arrives. Terminal `APPLIED`, `FAILED`, and `EXPIRED` history is not rewritten.

The Web UI must describe this boundary instead of claiming that device revocation stops an already delivered mock operation.

## QR-assisted Android login

QR login transfers authorization from a recently authenticated Web session to a signed-out Android app without transferring the Web session itself. It is a Kestrel cross-device protocol informed by OAuth device-flow guidance, not an implementation of RFC 8628. Exact payloads, endpoints, and status responses are documented in [Android QR login API](android-qr-login-api.md).

Supported deployments expose the Backend at `${KESTREL_PUBLIC_URL}/api/backend`. Devices without Google Play services can use password/TOTP/recovery-code or OIDC login instead.

Compare the server, username, device label, and matching code before approving. QR login starts sync, not remote control. Never store raw QR secrets, verifiers, access tokens, or refresh tokens in attempt rows.

### QR-specific threats and mitigations

| Threat                                                   | Mitigation                                                                                                                                                              |
| -------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| QR screenshot or shoulder surfing                        | Short expiry, high-entropy secret, single claim, Android/Web matching-code comparison, and explicit approval.                                                           |
| Attacker presents their own account QR to a victim       | Android prominently displays the confirmed server and username before exchange; the victim can cancel without creating a session.                                       |
| Remote phishing or attacker claims first                 | Web must compare the code shown on the Android device and review bounded device metadata; a competing claim cannot be replaced.                                         |
| Stolen old Web session creates persistent access         | Attempt creation requires a Web session created within the previous 10 minutes, and approval requires that same session to remain active.                               |
| Originating session is revoked after approval            | Exchange rechecks the authorizing session and revocation proactively denies unconsumed attempts.                                                                        |
| QR payload redirects Android to an attacker server       | Android never opens the scanned URL and requires origin confirmation before changing signed-out cloud settings.                                                         |
| Replay or concurrent exchange creates duplicate sessions | The exchange is bound to the secret and verifier and must create at most one session.                                                                                   |
| Exchange response is lost                                | Bounded deterministic credential recovery returns the same session and current refresh successor.                                                                       |
| Public polling causes database or request pressure       | User-initiated creation, an unexpired-row cap checked before QR rendering, short expiry, minimum poll interval, application backstops, and source-aware ingress limits. |
| Secrets leak through logs or caches                      | QR secret is in the URL fragment and request body only; responses use `Cache-Control: no-store`; logger redaction covers all QR credential names.                       |

## Threats and mitigations

| Threat                                               | Mitigation                                                                                             |
| ---------------------------------------------------- | ------------------------------------------------------------------------------------------------------ |
| User enumerates another account's session/device IDs | Every lookup includes authenticated `userId`; foreign IDs return not found.                            |
| Client links a device to another session             | `registeredSessionId` comes only from verified access-token claims.                                    |
| Stolen device ID/client ID authorizes polling        | Poll/state/ACK require a valid same-user bearer session plus matching server/client device IDs.        |
| Stolen Web session revokes all other access          | Non-current session/device revocation requires rate-limited current-password step-up.                  |
| Revoked Android silently re-enables itself           | Revoke the linked session with the device so that session cannot re-register it.                       |
| Sensitive request metadata leaks                     | Values are owner-only, control-stripped, length-bounded, and contain no tokens.                        |
| Revocation claims to cancel work already sent        | UI/API documentation explicitly distinguishes queued cancellation from delivered-command timeout.      |
| State reporting increases background tracking        | Reporting is opt-in, lease-bound, transition/heartbeat-based, and contains only coarse playback state. |

## Explicit limitations

- No FCM/push wake-up, remote wipe, permanent installation block, or remote undo.
- No IP geolocation or durable browser/device fingerprinting.
- No Android UI for managing all sessions/devices; management is Web-first.
- No selected place/route IDs in the first playback-state payload.
- Password changes do not automatically revoke all other sessions in this phase.
