# 0001. The server decides presence from two independent signals

**Status:** Accepted

## Context
Employees have an incentive to look "in office". A browser reports whatever its location API returns, and
mock-location apps make GPS trivial to fake. Anything the client concludes ("I am at the office") cannot be trusted.

## Decision
The client only *reports* (signed coordinates and accuracy); the **server decides**. An office check-in needs
two independent pieces of evidence:

1. **GPS** inside the office geofence, and
2. **network**: the request arrives from that office's egress IP range (CIDR). VPN ranges never count.

Offices may relax (2) with `network_required = false` (e.g. a site without managed Wi-Fi). Check-ins there are
credited with MEDIUM trust instead of HIGH.

## Consequences
- Faking presence now requires both spoofing GPS *and* being on the office network, which defeats the common
  "fake GPS from home" trick.
- Office egress ranges must be configured and kept current (reference data in Flyway).
- Employees on mobile data at a strict office go to review rather than being credited automatically.
- Requires the real client IP: nginx overwrites `X-Forwarded-For`, and Spring trusts it only from private proxies.
