<!-- Generated from docs/device-session-security.md by tools/public-docs/generate-public-docs.mjs. Do not edit. -->

# Device and session security

## Security goals

- Every session/device management operation is scoped to the authenticated user.
- Revoking a session immediately blocks subsequent guarded API requests, even if its access token has not expired.
- Revoking an Android device also revokes the session that last registered it and prevents new remote commands or state reports from that session.
- Device IDs and client device IDs are identifiers, not credentials.
- Session and device management responses never expose access tokens, refresh-token hashes, or Android `clientDeviceId` values.

Android must enforce local mock-location permission. Enabling remote control does not grant this permission.

## Step-up authentication

The following sensitive actions require the current account password:

- revoke a different session;
- revoke all sessions except the current one;
- revoke an Android device.

Revoking the current session, including sign-out, does not require password re-entry.

A stolen session alone is not enough to revoke other sessions or devices. Password checks are rate-limited and do not require a second TOTP code.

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

Revoking an older device with no linked session disables the device and expires queued commands, but does not revoke a session.

## Playback-state reporting

Android reports coarse playback state only while remote control is enabled, the user is signed in, and either the app is in the foreground or the location service is active. Reports do not include location updates.

## Remote-command cancellation boundary

Revocation prevents command creation and delivery after the revocation transaction and expires commands still in `QUEUED` state.

A `DELIVERED` command may already be executing on Android. Revocation cannot recall it, guarantee a remote undo, or guarantee a final ACK because the linked session may become invalid before ACK. Delivered commands retain the existing ACK-timeout behavior and eventually become `EXPIRED` if no result arrives. Terminal `APPLIED`, `FAILED`, and `EXPIRED` history is not rewritten.

## QR-assisted Android login

QR login transfers authorization from a recently authenticated Web session to a signed-out Android app without transferring the Web session itself. It is a Kestrel cross-device protocol informed by OAuth device-flow guidance, not an implementation of RFC 8628. Exact payloads, endpoints, and status responses are documented in [Android QR login API](android-qr-login-api.md).

Supported deployments expose the Backend at `${KESTREL_PUBLIC_URL}/api/backend`. Devices without Google Play services can use password/TOTP/recovery-code or OIDC login instead.

Compare the server, username, device label, and matching code before approving. QR login starts sync, not remote control.

### QR-specific threats and mitigations

| Threat                                                  | Mitigation                                                                                                            |
| ------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------- |
| Someone copies a QR code or scans it first              | Compare the matching code and device details before approving. Cancel if anything differs.                            |
| Someone presents a code for the wrong account or server | Check the server and username on Android. Do not open the scanned URL in a browser.                                   |
| Someone uses an old or revoked Web session              | Create the code within ten minutes of sign-in. The same Web session must remain active through approval and exchange. |
| The exchange response is lost                           | Retry the same exchange within the recovery window. This does not create a second session.                            |
| Excessive polling                                       | Clients must respect the polling interval. Operators must enforce per-source limits at ingress.                       |
| Credentials leak through logs or caches                 | Do not log credentials, QR payloads, or request bodies. Do not cache login responses.                                 |

## Explicit limitations

- No FCM/push wake-up, remote wipe, permanent installation block, or remote undo.
- No IP geolocation or durable browser/device fingerprinting.
- No Android UI for managing all sessions/devices; management is Web-first.
- Playback reports do not identify the selected place or route.
- Password changes do not automatically revoke all other sessions.
