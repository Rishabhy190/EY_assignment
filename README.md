# HybridTrack

**HybridTrack records whether employees work from the office (WFO) or from home (WFH).** It checks people in and out automatically with a geofence and does not trust what the phone claims. It also shows employees, managers and leadership the view each one needs.

- **Backend:** Java 17 · Spring Boot 3.5 · PostgreSQL 16 · Flyway
- **Frontend:** React 19 · TypeScript · installable PWA
- **Tooling:** Docker Compose · GitHub Actions

| Employee: automatic, verified check-in | Manager: review queue, outliers, team trend |
|---|---|
| ![Employee view](docs/screenshots/employee.png) | ![Manager view](docs/screenshots/manager.png) |
| **Leadership: trends, team comparison, utilisation** | **Mobile: a second device must be approved** |
| ![Leadership view](docs/screenshots/leadership.png) | ![Second device waiting for approval](docs/screenshots/mobile-second-device.png) |

---

## Quick start (one command)

You need Docker Desktop.

```bash
cp .env.example .env    # then set JWT_SECRET, e.g. openssl rand -base64 48
docker compose up --build
```

| What | Where |
|---|---|
| App | **http://localhost:3000** |
| API reference (Swagger UI) | http://localhost:3000/swagger-ui.html |

The stack runs with the `demo` profile. On first start it seeds a sample organisation with 37 employees in 4 teams (plus 4 managers and a leader), 3 offices and 60 days of history. It also enables a **location simulator**, so every scenario can be tried from a laptop. Geolocation and WebCrypto work because `localhost` counts as a secure context.

Demo data is generated relative to the first start and kept in the `pgdata` volume. To refresh it (e.g. before a demo on a later day), run `docker compose down -v && docker compose up --build`.

### Demo accounts

The password for all accounts is **`Demo@1234`**. The login page has one-click buttons for the first three.

| Role | Email | What to look at |
|---|---|---|
| Employee | `rahul.sharma@hybridtrack.dev` | Automatic check-in, simulator, history, transparency log |
| Manager | `vikram.mehta@hybridtrack.dev` | Platform Engineering: review queue, device approvals, outliers, trend, drill-down |
| Leadership | `ananya.rao@hybridtrack.dev` | Organisation KPIs, weekly trend, team comparison, office utilisation |
| Other managers | `priya.nair@…`, `arjun.kapoor@…`, `sneha.iyer@…` | Other teams; access is scoped to their own team |

The seeded data is designed so that every feature has something to show:
- **Rohan** is often late.
- **Kavya** is often absent.
- **Aditya** is always remote.
- **Neha** works short hours.
- **Sameer** has rejected and open integrity alerts.
- **Ishaan** has a new phone pending approval.
- **Karan and Pooja** share a tablet.
- **Meera** (Data & Analytics) checked in over the VPN.

### A 5-minute walkthrough

1. **Employee.** Sign in as Rahul and choose **Arrive at the office (office Wi-Fi)**. A signed ping is sent automatically and the result is *Checked in, Verified*. Click **Reset my day**, then try **Fake GPS from home** or **Fake GPS + corporate VPN**. Both are recorded but sent to the manager with plain-language reasons. Scroll down to **What the system recorded**: only the distance is stored, never coordinates.
2. **Manager.** Sign in as Vikram:
   - Approve or reject a flagged check-in. A note is required and the decision is audited.
   - Approve Ishaan's new phone.
   - Read why each outlier was flagged.
   - Click a name to open that person's 30-day history.
3. **Leadership.** Sign in as Ananya. Leadership sees organisation-wide trends against the 60% office target, compares teams and checks office utilisation. Only aggregates are shown, never an individual's record.

> Scenarios run in real time against the real rules. Jumping kilometres between scenarios within seconds is flagged as *impossible travel*, exactly as a spoofed phone would be. Use **Reset my day** between scenarios.

---

## Requirements coverage

| Requirement (from the brief) | Where it is implemented |
|---|---|
| Geofencing with automatic check-in and check-out | `office/domain/GeoFence` (haversine distance with an inside/boundary/outside buffer so the status doesn't flip-flop at the edge). `AttendanceService` turns pings into check-in, heartbeat and check-out. `location/useLocationTracker` pings automatically while the app is open. `EndOfDayJob` closes forgotten sessions at the last *verified* time. |
| Team and individual dashboards | Employee page (today, 30-day stats, calendar, event log) and manager page (today's board, members table, drill-down) |
| Outlier detection (late arrivals, absences) | `outlier/domain/rules`: frequent late, frequent absence, low office presence, short hours, integrity risk, and deviation from the team (z-score). Every flag states the observed value and the threshold it crossed. |
| Role-based views | Leadership: trends and team comparisons. Managers: team detail, outlier alerts and the review queue. Enforced server-side by `@PreAuthorize` and `org/AccessPolicy` (data scoping). |
| Responsive web page / PWA | Installable PWA (manifest, service worker, icons); responsive from 360 px phones to desktop |
| Secure handling of location data | Coordinates are evaluated in memory and discarded. Only the outcome and the distance are stored. No WFH location is stored at all. See [Security and privacy](#security-and-privacy). |
| User-friendly | Automatic check-in, plain-language results and reasons, one-screen dashboards, table views for every chart |
| Scalable | Stateless API, a pre-computed daily table for dashboards, set-based end-of-day job, indexed queries, caching. The scale-out path is in [DESIGN §15](docs/DESIGN.md). |

---

## How cheating is prevented

The **server decides** presence. The phone only reports what it sees, and every claim is checked against independent evidence.

| Trick | Defence |
|---|---|
| Fake-GPS app at home | GPS must agree with the **network the request comes from** (office egress IP ranges) |
| "Borrow" an office IP through the VPN | VPN ranges never count as office presence (`VPN_NETWORK`) |
| A colleague checks in for me (buddy punching) | Each browser holds a **non-extractable ECDSA key**. Only one device per person is active, and new devices need manager approval. A browser installation already bound to another user (a shared device) is caught at registration and also needs approval. |
| Replaying or editing a captured request | Single-use server nonce with a 60 s TTL, plus a signature over the exact body bytes |
| Forging `X-Forwarded-For` | nginx overwrites the header, and Spring trusts it only from internal proxies. Verified: a forged header gives `NETWORK_MISMATCH`. |
| Checking in, then going home | Hours count only up to the **last verified** ping. Leaving the geofence checks you out. |
| Teleporting between offices | Impossible-travel check (speed lower bound, no stored coordinates) |
| Mock-location tells (1 m accuracy, identical coordinates, wrong clock) | Soft signals downgrade trust from HIGH to MEDIUM and are visible to the manager |

Ambiguous evidence is **flagged for manager review, never auto-rejected**, because false accusations are costly. Trust levels:
- **HIGH:** GPS inside the geofence and the office network.
- **MEDIUM:** GPS inside, at an office that allows mobile data; or HIGH with a soft signal.
- **LOW:** any hard signal. The check-in goes to the review queue.

The full threat model (T1–T11) and decision table are in [DESIGN §10](docs/DESIGN.md).

## Security and privacy

- **Login:**
  - BCrypt (cost 12).
  - Lockout after 5 failures, plus rate limits per IP and per email.
  - Response time is the same for unknown emails, so attackers can't use it to find accounts.
  - Trade-off: a locked account (after 5 failures) answers `423`, which reveals that the email exists. The rate limits bound this.
- **Tokens:**
  - The access JWT lasts 15 minutes and is kept **in memory** only.
  - The refresh token is an HttpOnly, SameSite=Strict cookie. It is stored hashed and rotated on every use. Reusing an old one revokes the whole token family.
- **Authorisation:**
  - Every endpoint has a role rule.
  - Managers only see teams they manage and cannot approve their own items.
  - Leadership sees aggregates only.
- **HTTP:**
  - Same-origin API, so there is no CORS surface.
  - Strict CSP, `nosniff`, `no-referrer`, a Permissions-Policy that allows geolocation for this site only, and COOP.
  - RFC 7807 errors with stable codes.
- **Privacy:**
  - No raw coordinates are stored anywhere.
  - Employees can see everything recorded about them.
- **Audit:** device and alert decisions are written to `audit_log`.
- **Demo safety:** the simulator's IP header is honoured only in demo mode, and the app **refuses to start** with `demo` and `prod` profiles together.
- **Observability:**
  - `hybridtrack.pings.rejected{reason}` and `hybridtrack.integrity.alerts.raised{signal}` metrics.
  - A correlation ID on every log line and response.

---

## Architecture in one minute

```
Browser (React PWA) ──► nginx ──/api──► Spring Boot ──► PostgreSQL
  WebCrypto key           CSP           package-by-feature
  signs each ping         XFF fixed     pure domain/ rules
```

- **Package by feature:**
  - `org`, `office`, `auth`, `device`, `attendance`, `integrity`, `analytics`, `outlier`, `demo`, plus `common`.
  - Each feature has a **pure-Java `domain/`** (geofence, trust evaluation, daily status, outlier rules) with no database. It is framework-free except for the outlier rules, which are `@Component` beans so Spring's list injection picks up new rules; their logic is still unit-tested without a Spring context. All of these classes are unit-tested in milliseconds.
- **Three attendance tables:**
  - `attendance_event`: an append-only audit trail.
  - `attendance_session`: cheap heartbeat updates.
  - `daily_attendance`: a read model the dashboards read directly.
- **Configuration, not code:** policy (60% target, working days, outlier thresholds) lives in `application.yml`. Per-office work start, grace period and radius are reference data seeded by Flyway `V2`.

Full design, diagrams, threat model and the trade-off log are in **[docs/DESIGN.md](docs/DESIGN.md)**. Short decision records are in **[docs/adr/](docs/adr/)**.

```
backend/   Spring Boot service (src/main/java/com/hybridtrack/<feature>/...)
frontend/  React PWA (src/features/{employee,manager,leadership,simulator}, device/, location/)
docs/      DESIGN.md, adr/, screenshots/
```

## Running without Docker (for development)

You need Java 17, Node 22, and Docker for PostgreSQL.

```bash
cp .env.example .env   # if you have not already
docker compose up -d postgres
cd backend && DB_URL=jdbc:postgresql://localhost:5432/hybridtrack DB_USER=hybridtrack DB_PASSWORD=hybridtrack \
  JWT_SECRET=$(openssl rand -base64 48) REFRESH_COOKIE_SECURE=false \
  ./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
# in a second terminal, from the repo root:
cd frontend && npm install && npm run dev    # http://localhost:5173 (proxies /api to :8080)
```

## Tests

```bash
cd backend && ./mvnw verify        # 81 tests: unit + integration against real PostgreSQL (Testcontainers)
cd frontend && npm run lint && npm run build
```

- **Unit tests:** geofence edges, CIDR matching, signature verification (valid, tampered, wrong key), every row of the trust table, plausibility checks, daily-status precedence and time zones, and each outlier rule.
- **Integration tests:**
  - Signed check-in.
  - Replayed, tampered, unsigned and wrongly-signed pings rejected.
  - Spoofed GPS sent to review, and VPN flagged.
  - Check-out and WFH rules, including WFH to office.
  - Device approval.
  - The end-of-day job.
  - Role and team scoping (403s).
- **CI:** runs all of the above and builds both Docker images on every pull request and every push to main (`.github/workflows/ci.yml`).

## Reviewing the history

The history is in build order. Each commit is one reviewable step with a message explaining *what* changed and *why*:

1. Design doc and scaffold.
2. Backend skeleton and schema.
3. Common security baseline.
4. Org and office.
5. Auth.
6. Device binding.
7. Signed pings and trust.
8. End-of-day job.
9. Analytics and outliers.
10. Demo profile.
11. Integration tests.
12. Frontend foundation.
13. Employee, manager and leadership UIs.
14. Docker, CI and observability.
15. UI polish: a small design system (tokens and primitives), redesigned employee, manager and leadership pages and sign-in, refreshed screenshots.
16. Review fixes: dead-code removal, doc corrections and small bug fixes.

The `fix:` commits record real problems found by running the system end to end, with their root cause. Two examples: an insert-ordering bug when switching from WFH to the office, and a colour pair that failed the colour-blindness check.

## Known limitations

These are listed honestly. The next steps are in [DESIGN §19](docs/DESIGN.md).

- **Tracking only while the app is open:** browsers give web apps no reliable background geolocation. A native wrapper would add OS geofencing.
- **No device integrity check:** there is no hardware attestation or mock-location detection.
- **Network evidence depends on configuration:** it relies on each office's egress IP ranges being configured.
- **Not yet modelled:**
  - leave and holidays (the absence rule warns about this)
  - SSO
  - an office admin UI
  - notifications
  - automated data-retention purges
- **No reviewer for managers and leaders:** they have no team or line manager in this model, so their own flagged check-ins and new devices have no reviewer in v1. Production would route them to the next level (e.g. leadership or an HR admin).
- **Single-instance:** rate limits, cache and the scheduled job assume one instance. Redis and ShedLock are the documented path to scaling out.
