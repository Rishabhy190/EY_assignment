# 0002. Bind attendance to a device with a non-extractable key

**Status:** Accepted

## Context
"Buddy punching" (a colleague checks in for you) and scripted or replayed requests are the next tricks once
location is verified. Passwords are shareable, and browser fingerprints are fuzzy and privacy-invasive.

## Decision
- On first use, the browser generates an **ECDSA P-256 key pair in WebCrypto with `extractable: false`** and keeps
  it in IndexedDB. Only the public key leaves the device.
- A user's first device is trusted automatically. Any further device, or a browser already used by another
  employee, waits for **manager approval**. Approving it revokes the previous device. One active device per person
  (a partial unique index enforces it).
- Every ping fetches a **single-use server nonce** (60 s TTL, consumed atomically) and signs the **exact JSON
  bytes**. The server consumes the nonce and verifies the signature before acting on any of the content.

## Alternatives
WebAuthn/passkeys (stronger, but a heavier UX and setup for a check-in heartbeat); device fingerprinting (weak,
privacy cost); hardware attestation (needs native apps, see ADR 0007).

## Consequences
- A replayed, edited or forged ping fails; attendance cannot be recorded from someone else's phone without the
  manager noticing.
- A lost or replaced phone needs a manager approval.
- A determined user with devtools can still sign arbitrary coordinates *on their own approved device*. That is
  why location is never trusted alone (ADR 0001).
