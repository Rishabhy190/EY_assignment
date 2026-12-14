# 0007. Deliver a PWA rather than native apps

**Status:** Accepted

## Context
The brief asks for a responsive web page or PWA. Native apps would offer OS geofencing in the background and
device attestation, at the cost of two extra codebases and store distribution.

## Decision
A single React PWA: installable, responsive, served from the same origin as the API. Location is read while the
app is open: on open, on returning to the tab, and on a 5-minute heartbeat. The service worker caches the app
shell only, never API responses.

## Consequences
- One codebase, instant updates, works on any device with a browser.
- No reliable background check-in: an employee who never opens the app is not checked in. Mitigations: sessions
  close at the last verified ping (no credit for unverified time), and the "short hours" and "absence" rules
  surface the pattern.
- No hardware attestation or mock-location detection. Mitigated by network evidence (ADR 0001) and device
  binding (ADR 0002). A native wrapper is the documented next step.
