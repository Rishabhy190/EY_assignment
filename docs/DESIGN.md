# HybridTrack: Design Document

**WFH/WFO attendance tracking with geofencing, outlier insights and role-based views**

| | |
|---|---|
| **Status** | Approved for implementation (v1.0) |
| **Author** | Rishabh Chaudhary |
| **Audience** | Reviewers, contributors, and anyone extending or operating the system |
| **Related** | [README](../README.md) (setup and demo), Swagger UI at `/swagger-ui.html` (live API reference) |

---

## Table of contents

1. [Context and problem statement](#1-context-and-problem-statement)
2. [Goals and non-goals](#2-goals-and-non-goals)
3. [Users and roles](#3-users-and-roles)
4. [Requirements traceability](#4-requirements-traceability)
5. [System overview](#5-system-overview)
6. [Technology choices](#6-technology-choices)
7. [Application structure](#7-application-structure)
8. [Domain model](#8-domain-model)
9. [Attendance rules](#9-attendance-rules)
10. [Integrity and anti-cheat design](#10-integrity-and-anti-cheat-design)
11. [Outlier detection](#11-outlier-detection)
12. [Security and privacy](#12-security-and-privacy)
13. [Role-based access and data scoping](#13-role-based-access-and-data-scoping)
14. [API overview](#14-api-overview)
15. [Scalability and performance](#15-scalability-and-performance)
16. [Observability and operations](#16-observability-and-operations)
17. [Testing strategy](#17-testing-strategy)
18. [Decision log: trade-offs at a glance](#18-decision-log-trade-offs-at-a-glance)
19. [Known limitations and future work](#19-known-limitations-and-future-work)
20. [Glossary](#20-glossary)

---

## 1. Context and problem statement

Large organisations run **hybrid-work policies** such as "be in the office at least 3 days a week". To manage the policy fairly, three groups need different answers:

- **Employees:** "Did my office day count? What does my record look like?"
- **Managers:** "Who is in today, who is struggling with the policy, and is anything suspicious?"
- **Leadership:** "Is the policy working, and which teams and offices are above or below target?"

Today this data is usually self-reported or comes from badge swipes, which miss WFH days. **HybridTrack** records WFO/WFH attendance **automatically, from the employee's phone, using geofences around office locations**, and turns the data into insights for each role.

Attendance data feeds performance and policy conversations, so the system must be:

1. **Trustworthy:** hard to cheat, with every decision explainable and auditable.
2. **Privacy-respecting:** it collects only what it needs, and never builds a location history of employees.
3. **Low-friction:** check-in happens on its own; employees should not have to think about it.

These three forces pull against each other: more verification means more friction and more data. Most of the decisions below are about balancing them.

---

## 2. Goals and non-goals

### Goals

| # | Goal | Measured by |
|---|---|---|
| G1 | Automatically determine WFO vs WFH per employee per day | Daily status derived without manual entry for the common case |
| G2 | Make cheating **hard, detectable and reviewable** | Every known bypass in §10 has at least one countermeasure |
| G3 | Role-tailored insights: individual, team, organisation | Three dashboards, each scoped server-side to the viewer's role |
| G4 | Flag attendance anomalies with **human-readable reasons** | Every outlier carries the rule, the value and the threshold |
| G5 | Secure by default; minimal personal data | No raw coordinates stored; all access authenticated and scoped |
| G6 | Easy for a team to understand, run and extend | One-command local run, package-by-feature layout, tests, API docs |
| G7 | Horizontally scalable to many teams and a large user base | Stateless API, indexed read models, no per-instance state |

### Non-goals (v1)

- **Native mobile apps.** A PWA meets the brief (see §6.3 for what we give up).
- **Leave and holiday management.** We assume an HRMS owns this; v1 treats Mon–Fri as working days.
- **Payroll or HR system integration.**
- **Continuous background tracking.** Browsers do not allow it, and we would not want it for privacy reasons anyway.
- **An admin console for offices.** Geofences are predefined (per the PRD) through migrations and configuration.
- **SSO (Azure AD / Okta).** The design allows for it (§19); v1 ships username/password with JWT.

---

## 3. Users and roles

| Role | Who | Sees | Can do |
|---|---|---|---|
| `EMPLOYEE` | Every staff member | Only their own attendance | Check in automatically, start WFH, end the day, view own history |
| `MANAGER` | Line managers (also employees) | Their own data plus **members of teams they manage** | Everything an employee can, plus review integrity alerts, approve devices, view team outliers |
| `LEADERSHIP` | Senior leaders (also employees) | Their own data plus **organisation-wide aggregates** | View trends, team and office comparisons, compliance |

A user has exactly one role. Managers and leaders still record their own attendance, because every role includes the employee capabilities.

Leadership sees **aggregates, not individuals**. This is a deliberate privacy choice (need-to-know): individual follow-up is the line manager's job.

---

## 4. Requirements traceability

Every PRD requirement maps to a part of the design. Reviewers can use this table as a checklist.

| PRD requirement | Design answer | Where |
|---|---|---|
| Detect and record location to determine WFH/WFO | Signed location pings; the server evaluates geofence, network and device | §9, §10 · `attendance`, `integrity`, `office` |
| Automatic check-in/check-out on geofence boundaries | Presence pings open and close office sessions, with hysteresis; the client pings automatically while open | §9.2 · `AttendanceService`, `office/domain/GeoFence`, `location/useLocationTracker` |
| Team-level attendance summaries | Manager dashboard: today's board, 30-day trend, member table | §14 · `analytics` |
| Individual records and patterns | Employee page: calendar, history, WFO % against policy, late days | §14 · `analytics` |
| Outlier detection (late arrivals, absences…) | Rule engine plus team-relative z-score, with readable reasons | §11 · `outlier` |
| Leadership view: trends and team comparisons | Org KPIs, weekly trend, team comparison, office utilisation | §14 · `analytics` |
| Manager view: team detail and outlier alerts | Member drill-down, outliers, integrity review queue | §13, §14 |
| Responsive web page or PWA | React PWA: installable, mobile-first | §6.3 · `frontend/` |
| **NFR:** secure handling of location and attendance data | No raw coordinates stored, TLS, JWT, RBAC, audit log, rate limits | §12, §13 |
| **NFR:** user-friendly, quick insights | KPI cards first, drill-down second; automatic check-in | §7.4 |
| **NFR:** scalable to many teams and users | Stateless API, read model, indexes, caching, partition-ready | §15 |
| **Assumption:** GPS-enabled smartphones | Location permission is required for attendance actions | §9.1 |
| **Assumption:** predefined geofences | Offices seeded by migration and configuration | §8 |

---

## 5. System overview

```mermaid
flowchart LR
    subgraph Device["Employee phone / laptop"]
        PWA["React PWA<br/>Geolocation API<br/>WebCrypto device key"]
    end

    subgraph Edge["Edge"]
        NGINX["Nginx<br/>TLS, static files,<br/>reverse proxy /api"]
    end

    subgraph App["Application tier (stateless, N instances)"]
        API["Spring Boot API<br/>Security · Attendance · Integrity<br/>Analytics · Outliers"]
        JOB["Scheduled jobs<br/>end-of-day finalisation"]
    end

    subgraph Data["Data tier"]
        PG[("PostgreSQL<br/>Flyway-managed schema")]
    end

    PWA -- "HTTPS, JWT,<br/>signed pings" --> NGINX
    NGINX -- "/api/* + X-Forwarded-For" --> API
    API --> PG
    JOB --> PG
```

**How a check-in works, in one paragraph.** While the app is open, the PWA reads the phone's GPS. It asks the server for a one-time **challenge**, **signs** the location with a key that never leaves the device, and sends it. The server checks the signature, the challenge, the GPS position against office **geofences**, and the **network** the request came from. It then gives the event a **trust level** and either credits the office day or sends it to the manager for review. Dashboards read from a pre-aggregated **daily attendance** table, so they stay fast.

### 5.1 Key flow: signed presence ping

```mermaid
sequenceDiagram
    autonumber
    participant P as PWA
    participant A as API
    participant DB as PostgreSQL

    P->>A: POST /attendance/challenge (JWT)
    A->>DB: store nonce (single use, TTL 60s)
    A-->>P: { nonce, expiresAt }
    Note over P: read GPS (lat, lng, accuracy)<br/>sign the exact request body bytes<br/>with the non-extractable ECDSA key
    P->>A: POST /attendance/ping { action, latitude, longitude, accuracyM, nonce, deviceId, clientTimestamp } with X-Device-Signature header
    A->>DB: consume nonce (delete; must affect exactly 1 row)
    A->>A: verify signature with device public key
    A->>A: resolve client IP → OFFICE / VPN / OTHER network
    A->>A: geofence check + risk signals → TrustLevel
    alt HIGH or MEDIUM trust
        A->>DB: open / extend / close session, append event, recompute daily record
    else LOW trust
        A->>DB: append event, raise IntegrityAlert (pending manager review)
    end
    A-->>P: { status, trustLevel, message }
```

### 5.2 Key flow: device registration

```mermaid
sequenceDiagram
    autonumber
    participant P as PWA
    participant A as API
    participant M as Manager

    Note over P: first login on this browser:<br/>generate ECDSA P-256 key pair<br/>(private key non-extractable, kept in IndexedDB)
    P->>A: POST /devices { publicKey, installationId, label }
    alt user has no active device AND installationId not used by another user
        A-->>P: ACTIVE (trust on first use)
    else otherwise
        A-->>P: PENDING_APPROVAL
        A->>M: appears in "Device approvals"
        M->>A: approve / reject (audited)
    end
```

---

## 6. Technology choices

### 6.1 Backend

| Concern | Choice | Why | Alternative considered |
|---|---|---|---|
| Language/runtime | **Java 17 (LTS)** | The most widely deployed enterprise LTS. Upgrading to 21 (virtual threads) is a one-line change. | Java 21: newer, but 17 matches most enterprise baselines |
| Framework | **Spring Boot 3.5** | Enterprise standard, a large hiring pool, and mature security, data and observability support | Quarkus/Micronaut: faster start-up, smaller ecosystem |
| Security | **Spring Security** with its built-in **OAuth2 Resource Server JWT** support | Uses framework-validated JWT handling instead of a hand-written filter, and makes swapping in an SSO provider easy later | Custom JWT filter: more code, more risk |
| Persistence | **PostgreSQL + Spring Data JPA** | Relational data (users → teams → offices), strong aggregates, JSONB for risk signals, partitioning available | MongoDB: weaker for relational reporting queries |
| Migrations | **Flyway** | Versioned, reviewable schema changes; safe for team collaboration | Hibernate `ddl-auto`: unsafe outside prototypes |
| Validation | Jakarta Bean Validation on DTOs (Java `record`s) | Declarative, consistent 400 responses | Manual checks |
| Errors | `@RestControllerAdvice` returning RFC 7807 `ProblemDetail` | One standard error shape for every client | Ad-hoc error bodies |
| API docs | **springdoc-openapi / Swagger UI** | Live, always-current contract for frontend and integrators | Hand-written docs that drift |
| Rate limiting | **Bucket4j** (in-memory token buckets) | Small and well understood. Can be backed by Redis when multi-instance (§15). | API gateway: right at scale, heavy for v1 |
| Caching | Spring Cache + **Caffeine** | Leadership aggregates are expensive and change slowly | Redis: needed only when there are many instances |
| Boilerplate | **No Lombok**; records for DTOs | Explicit code that is easy to read and review; no annotation-processor surprises | Lombok: less typing, more magic |

### 6.2 Frontend

| Concern | Choice | Why |
|---|---|---|
| Framework | **React 19 + TypeScript + Vite** | Popular, typed, fast builds |
| PWA | `vite-plugin-pwa` (Workbox) | Manifest, install prompt and app-shell caching with little code |
| Server state | **TanStack Query** | Caching, retries, loading and error states without hand-rolled logic |
| Styling | **Tailwind CSS** | Consistent, responsive UI without a heavy component library |
| Charts | **Recharts** | Declarative React charts covering the trends and comparisons we need |
| Device crypto | **WebCrypto API** + IndexedDB | Built into the browser; supports **non-extractable** private keys |

### 6.3 Why a PWA rather than a native app

| | PWA (chosen) | Native app |
|---|---|---|
| Time to market | One codebase, no app-store review | Two codebases (or React Native) plus store releases |
| Install | "Add to home screen" from a link | MDM or app-store distribution |
| Geolocation | Only while the app is open | Background OS geofencing |
| Mock-location detection | Not available | Android exposes `isMock` |
| Device identity | WebCrypto key (good) | Hardware keystore / attestation (best) |

**Trade-off accepted:** check-in happens when the employee opens the app (for example on arrival), not silently in the background. We make up for the weaker device guarantees with **server-side** network verification and review (§10). The backend API is client-agnostic, so a native client can be added later without changing it.

---

## 7. Application structure

### 7.1 Repository layout

```
hybridtrack/
├── backend/                     Spring Boot service (Maven)
├── frontend/                    React PWA (Vite)
├── docs/
│   ├── DESIGN.md                this document
│   └── adr/                     short Architecture Decision Records
├── docker-compose.yml           postgres + backend + frontend (nginx)
├── .env.example                 every configurable secret/setting, no real values
├── .github/workflows/ci.yml     build + test both apps on every PR and push to main
└── README.md                    quick start, demo accounts, screenshots
```

### 7.2 Backend: package by feature

Code is grouped by **business capability**, not by technical layer. A contributor working on outliers finds everything they need in `outlier/`, and features can be split into separate services later if needed.

```
backend/src/main/java/com/hybridtrack/
├── HybridTrackApplication.java
├── common/
│   ├── config/        SecurityConfig, OpenApiConfig, ClockConfig, WebConfig, PolicyProperties,
│   │                  DemoProperties, DemoSafetyGuard
│   ├── security/      CurrentUser (+ argument resolver), ClientIpResolver, RateLimiter (Bucket4j),
│   │                  SecurityProperties, RateLimitProperties, ProblemDetailsSecurityHandler
│   ├── web/           RequestIdFilter (correlation id in logs and responses)
│   ├── error/         ApiException, GlobalExceptionHandler (RFC 7807 problem+json with a `code`)
│   ├── persistence/   BaseEntity (UUID assigned in code)
│   └── audit/         AuditLog entity, AuditService
├── auth/              AuthController, AuthService, TokenService, RefreshToken (+ repository)
├── org/               User, Team, Role, repositories, OrgService, AccessPolicy (who may see whom), MeController
├── office/            Office, OfficeNetwork, OfficeService, OfficeController, GeofenceProperties
│   └── domain/        GeoFence (haversine + hysteresis), GeoPoint, Zone, IpRangeMatcher (CIDR), NetworkType
├── device/            Device, DeviceStatus, DeviceController, DeviceService
│   └── domain/        SignatureVerifier (ECDSA P-256)
├── attendance/        AttendanceController, AttendanceService (write path), AttendanceQueryService,
│   │                  AttendanceSession, AttendanceEvent, DailyAttendance (+ DailyAttendanceService),
│   │                  PingNonce, EndOfDayJob, AttendanceStatsRepository/Service, PingMetrics
│   └── domain/        DailyStatusCalculator, WorkMode, ReviewStatus, DailyStatus, EventType, PingAction
├── integrity/         IntegrityAlert, IntegrityController, IntegrityService, IntegrityProperties
│   └── domain/        TrustEvaluator, PlausibilityChecks, ReasonFormatter, RiskSignal, TrustLevel
├── analytics/         AnalyticsController, AnalyticsService, AnalyticsDtos (read-only queries)
├── outlier/           OutlierController, OutlierService, OutlierProperties
│   └── domain/        OutlierDetector, MemberStats, TeamStats, rules/ (one class per rule)
└── demo/              DemoDataSeeder, DemoService, DemoController (active ONLY in the `demo` profile)

backend/src/main/resources/
├── application.yml            defaults (thresholds, policy, security)
├── application-demo.yml       demo profile: seeding + simulator support
└── db/migration/              V1 schema, V2 reference offices, V3/V4 deferred cross-aggregate FKs
```

### 7.3 Layering rules (the conventions every contributor follows)

```mermaid
flowchart TB
    C["Controller<br/>HTTP, DTO validation, no business logic"] --> S["Service<br/>transactions, orchestration, access scoping"]
    S --> D["domain/<br/>PURE Java: rules and calculations<br/>no DB, injected Clock"]
    S --> R["Repository<br/>Spring Data JPA, persistence only"]
```

1. **Controllers** translate HTTP into service calls. They never contain business rules and never return JPA entities; they return DTO `record`s.
2. **Services** own transactions and call `AccessPolicy` before reading any data that belongs to someone else.
3. **`domain/` classes are pure Java.** Geofence maths, trust evaluation and daily status have no framework dependencies. The one exception is the outlier rules: each is a `@Component` so that Spring's list injection picks up a new rule, but their logic is still unit-tested without a Spring context. All of them are deterministic. **Business rule changes happen here.**
4. **Time is injected** (`java.time.Clock`), never `LocalDateTime.now()`. Tests can freeze time, and time-zone bugs stay visible.
5. **Features talk to each other through services, never through another feature's repository.**
6. **Thresholds live in `application.yml`** (bound to `@ConfigurationProperties`), not in code. Policy changes are configuration changes.

### 7.4 Frontend structure

```
frontend/src/
├── api/              client.ts (in-memory JWT, single-flight refresh, problem+json errors),
│                     endpoints.ts (one function per endpoint), types.ts (DTOs)
├── auth/             AuthProvider, RequireRole route guard (UX only), LoginPage
├── device/           deviceKey.ts: WebCrypto key generation, IndexedDB storage, registration, signing
├── location/         pingService.ts (challenge -> sign -> ping), useLocationTracker (automatic pings)
├── features/
│   ├── employee/     EmployeePage, TodayCard, DeviceNotice
│   ├── manager/      ManagerPage, ReviewQueue, DeviceApprovals, OutlierList, TeamTrendChart,
│   │                 TodayBoard, MembersTable, MemberDrawer
│   ├── leadership/   LeadershipPage, OrgTrendChart, TeamComparison, OfficeUtilisation
│   └── simulator/    SimulatorContext + SimulatorPanel (demo-only location/network scenarios)
├── components/       ui.tsx (Card, StatGroup/Stat, badges, Button, Segmented, Disclosure, Notice, Avatar, TABLE styles), Layout, AttendanceHistory (calendar + stats)
├── lib/              status.ts (one source of truth for status labels/colours), format.ts
└── App.tsx           routes: /login, /me, /team, /organisation
```

**UX principle:** each screen answers its main question in the first viewport through KPI tiles (e.g. "In the office since 09:41 · Verified"). Detail comes on drill-down.

---

## 8. Domain model

```mermaid
erDiagram
    OFFICE ||--o{ OFFICE_NETWORK : "has egress ranges"
    OFFICE ||--o{ APP_USER : "home office of"
    TEAM ||--o{ APP_USER : "has members"
    APP_USER ||--o{ TEAM : "manages"
    APP_USER ||--o{ DEVICE : "registers"
    APP_USER ||--o{ ATTENDANCE_SESSION : "works in"
    APP_USER ||--o{ ATTENDANCE_EVENT : "generates"
    APP_USER ||--o{ DAILY_ATTENDANCE : "has one per day"
    ATTENDANCE_EVENT ||--o| INTEGRITY_ALERT : "may raise"

    OFFICE {
        uuid id PK
        string name
        double latitude
        double longitude
        int radius_m
        string timezone "e.g. Asia/Kolkata"
        time work_start "e.g. 09:30"
        int grace_minutes
        int capacity
        boolean network_required
    }
    OFFICE_NETWORK {
        uuid id PK
        uuid office_id FK
        string cidr "e.g. 203.0.113.0/24"
        string type "OFFICE_LAN | VPN"
    }
    TEAM {
        uuid id PK
        string name
        uuid manager_id FK
    }
    APP_USER {
        uuid id PK
        string email UK
        string password_hash
        string full_name
        string role "EMPLOYEE | MANAGER | LEADERSHIP"
        uuid team_id FK
        uuid home_office_id FK "drives timezone, work start, lateness"
        int failed_logins
        timestamp locked_until
    }
    DEVICE {
        uuid id PK
        uuid user_id FK
        string public_key "SPKI, base64"
        string installation_id
        string status "ACTIVE | PENDING_APPROVAL | REJECTED | REVOKED"
        boolean shared_installation
    }
    ATTENDANCE_SESSION {
        uuid id PK
        uuid user_id FK
        date work_date
        string mode "WFO | WFH"
        uuid office_id FK
        timestamp started_at
        timestamp last_verified_at
        timestamp ended_at
        string trust_level
        string review_status "NOT_REQUIRED | PENDING | APPROVED | REJECTED"
        int version "optimistic locking"
    }
    ATTENDANCE_EVENT {
        uuid id PK
        uuid user_id FK
        uuid device_id FK
        uuid session_id FK
        string type "CHECK_IN | CHECK_OUT | WFH_START | DAY_END | REJECTED_PING"
        timestamp occurred_at "server time"
        string network "OFFICE_LAN | VPN | OTHER"
        int distance_m "to nearest office, NOT raw coords"
        int accuracy_m
        string trust_level
        jsonb risk_signals
    }
    DAILY_ATTENDANCE {
        uuid user_id PK
        date work_date PK
        string status "WFO | WFH | PENDING_REVIEW | ABSENT"
        timestamp first_check_in
        timestamp last_check_out
        int worked_minutes
        boolean late
    }
    INTEGRITY_ALERT {
        uuid id PK
        uuid event_id FK
        uuid user_id FK
        jsonb reasons
        string status "OPEN | APPROVED | REJECTED"
        uuid resolved_by FK
        string resolution_note
    }
```

Supporting tables: `ping_nonce` (single-use challenges), `refresh_token` (hashed), `audit_log` (who did what, when, to what, why).

### Why three attendance tables

| Table | Role | Write pattern |
|---|---|---|
| `attendance_event` | **Append-only audit trail.** Every accepted, flagged or rejected attempt. Never updated. | Insert on each state change or rejection |
| `attendance_session` | **Working state.** One row per continuous WFO or WFH stint. Heartbeats only bump `last_verified_at`. | Update by primary key (cheap) |
| `daily_attendance` | **Read model** for dashboards: one row per user per day, recomputed from sessions | Upsert on change and at end of day |

This is lightweight **CQRS**: writes go to the event and session tables, and reads come from a compact, indexed daily table. Dashboards never scan raw events. The daily table can be **rebuilt** from sessions at any time, so a rule change (for example the grace period) can be replayed over history.

---

## 9. Attendance rules

All rules live in `attendance/domain` and `office/domain`, and their parameters come from configuration.

### 9.1 Preconditions for any attendance action

| Check | Failure result |
|---|---|
| Valid JWT | `401` |
| Device registered and `ACTIVE` | `403 DEVICE_NOT_APPROVED` |
| Nonce exists, unexpired (60 s), unused (consumed atomically) | `401 INVALID_CHALLENGE`, logged as `REJECTED_PING` |
| ECDSA signature valid for this device's public key | `401 INVALID_SIGNATURE`, logged |
| GPS accuracy ≤ **100 m** | `422 LOCATION_TOO_IMPRECISE`: "move near a window and retry" (not treated as suspicious) |
| Rate limit (for example 30 pings/min per user) | `429` |

### 9.2 Geofence evaluation with hysteresis

The distance to each office uses the **haversine** formula. Each office has a radius `R` (for example 150 m) and a shared **exit buffer** `B` (for example 50 m):

```
distance ≤ R          → INSIDE      (can check in)
R < distance ≤ R + B  → BOUNDARY    (keeps current state, no flip-flopping)
distance > R + B      → OUTSIDE     (can check out)
```

**Why hysteresis:** GPS readings jitter by tens of metres. Without a buffer, someone sitting near the edge of the geofence would be checked in and out every few minutes.

### 9.3 Session lifecycle (automatic check-in/out)

The app sends a `PRESENCE` ping when opened and every **5 minutes** while it stays open (a heartbeat).

| Current state | Ping result | Action |
|---|---|---|
| No open office session | INSIDE + credited trust | **Check-in:** open WFO session, event `CHECK_IN` |
| No open office session | INSIDE + LOW trust | Open session with `review_status = PENDING`, raise integrity alert |
| Open office session | INSIDE or BOUNDARY | Heartbeat: set `last_verified_at = now` |
| Open office session | OUTSIDE | **Check-out:** close session at `now`, event `CHECK_OUT` |
| Open office session | INSIDE a *different* office | Check-out, then evaluate a check-in at the new office in the same ping (same trust rules, so an implausible jump is flagged) |
| Any | Explicit `END_DAY` | Close any open session |
| Open at end of day | (no ping) | End-of-day job closes it at **`last_verified_at`** |

WFH works similarly. The employee taps **Work from home**, which is allowed only when OUTSIDE every geofence. This opens a WFH session; `END_DAY` closes it. While WFH we store only "outside all offices", never where the employee actually is.

**Trade-off: hours come from *verified* presence.** If an employee checks in at 09:30 and never opens the app again, the day still **counts as WFO** (the policy is about days in office), but verified hours stop at the last ping. This blocks "check in and walk out" without punishing normal use, and the `SHORT_HOURS` outlier rule (§11) surfaces only *persistent* patterns.

### 9.4 Daily status

Status is computed per user per working day (Mon–Fri) in the **time zone of the user's home office**, by `DailyStatusCalculator`. The first matching rule wins:

1. **`WFO`:** at least one office session that is credited (trust HIGH or MEDIUM, or LOW and approved by the manager).
2. **`PENDING_REVIEW`:** office sessions exist, but all of them are awaiting review.
3. **`WFH`:** a WFH session exists.
4. **`ABSENT`:** no activity (set by the end-of-day job).

**Late:** the first session start (WFO or WFH) is after `work_start + grace_minutes` (for example 09:30 + 15 min), measured in the office's local time.

**End-of-day job:** runs hourly. For every office whose local date has rolled over, it closes open sessions and **upserts** daily records for every user, marking `ABSENT` where there was no activity. It is **idempotent**, so running it twice (or on two instances) gives the same result. ShedLock can be added when there are multiple instances (§15).

---

## 10. Integrity and anti-cheat design

### 10.1 Principles

1. **The client is never trusted.** The browser collects evidence; the **server decides**. Editing the frontend code achieves nothing.
2. **Several independent signals.** One signal (GPS) can be faked. Faking GPS **and** the network **and** the device key at the same time is much harder.
3. **Score and flag; do not silently block.** A false accusation damages trust in the system. Ambiguous cases go to the manager **with reasons attached**, and the manager decides.
4. **Everything is auditable.** Events are append-only, and every manual decision records who, when and why.

### 10.2 Threat model

| # | What an employee might try | Countermeasure | Residual risk |
|---|---|---|---|
| T1 | **Fake-GPS app** (mock location) to appear in the office from home | WFO needs GPS inside the geofence **and** a request from the office's LAN egress IP range (checked server-side from the TCP connection). From home, the network check fails, so the event gets LOW trust and goes to review. | Low, if office Wi-Fi is the norm (see T3) |
| T2 | **Corporate VPN** from home to get an "office" IP | VPN egress ranges are registered separately as `type = VPN` and **never** count as office presence. GPS "inside" plus VPN is a contradiction, so it is flagged. | Low |
| T3 | Being in the office **on mobile data** (not on office Wi-Fi) | Not cheating, but no network proof. If `office.network_required = true` (default) it goes to review; if `false`, it is credited as MEDIUM trust. Configured per office. | A policy choice, made explicit |
| T4 | **Buddy punching:** a colleague in the office checks in for you | **Device binding.** Pings must be signed by the employee's own registered device key. A colleague logged in as you on *their* phone has an unregistered device, so the ping is rejected and a device-approval request goes to the manager. | Physically handing over your own phone; then a manager sees no movement pattern difference. Accepted. |
| T5 | **Sharing one phone** between several accounts | Each browser has an `installationId`. If a second user registers from an installation already bound to someone else, it is flagged `SHARED_DEVICE` and needs manager approval. | Clearing browser storage creates a "new" device, which itself needs approval |
| T6 | **Scripted / replayed requests** (curl with fake coordinates) | Every ping needs a fresh **single-use, 60-second nonce** signed by a **non-extractable** private key. Scripts have no key, and replays reuse a consumed nonce. | Low |
| T7 | **Changing the phone clock** | All timestamps are **server time**. A client clock more than 5 minutes off is recorded as a soft `CLOCK_SKEW` signal. | None |
| T8 | **Check in, then leave** | Hours count only verified presence (§9.3). Leaving the geofence with the app open checks you out; without the app, hours stop at the last ping. Persistently short days are flagged by `SHORT_HOURS`. | The day still counts as WFO by design |
| T9 | **Teleporting:** spoofed jumps between locations | `IMPOSSIBLE_TRAVEL`: implied speed between consecutive pings over 200 km/h | Low |
| T10 | **Altering records afterwards** | No API edits events. Manager decisions go through the review workflow and are written to `audit_log`. | Database admin access, which is an operational control |
| T11 | **Guessing or sharing passwords** | BCrypt (cost 12), lockout after 5 failures for 15 minutes, login rate limit | Credential sharing is partly covered by device binding (T4) |

### 10.3 Risk signals

| Signal | Kind | Meaning |
|---|---|---|
| `NETWORK_MISMATCH` | **Hard** | GPS says inside the office, but the network is not office LAN (and the office requires it); or the network is office LAN but GPS says outside |
| `VPN_NETWORK` | **Hard** | Request came through a corporate VPN egress range while claiming office presence |
| `IMPOSSIBLE_TRAVEL` | **Hard** | Implied speed since the previous ping is over 200 km/h |
| `SHARED_DEVICE` | **Hard** | Installation is bound to another user. Enforced at device registration, not evaluated per ping: a browser installation already bound to another user needs manager approval before it can sign pings. |
| `CLOCK_SKEW` | Soft | Client clock more than 5 minutes from server time |
| `SUSPICIOUS_ACCURACY` | Soft | Reported accuracy below 2 m. Real phones rarely report this; mock tools often do. |
| `STATIC_COORDINATES` | Soft | Identical coordinates (to 7 decimal places) in 3 or more consecutive pings |

`STATIC_COORDINATES` is only **soft** because Wi-Fi-based indoor positioning can legitimately return identical fixes. Treating it as hard would flag honest people sitting at their desks.

### 10.4 Trust evaluation (decision table)

`TrustEvaluator` is a pure function: `(geofenceResult, networkType, office.networkRequired, signals) → TrustLevel`.

| GPS | Network | Hard signal? | Soft signal? | Trust | Effect |
|---|---|---|---|---|---|
| INSIDE | OFFICE_LAN | no | no | **HIGH** | WFO credited |
| INSIDE | OFFICE_LAN | no | yes | **MEDIUM** | WFO credited, signal recorded |
| INSIDE | OTHER, office allows it | no | any | **MEDIUM** | WFO credited |
| INSIDE | OTHER, office requires LAN | yes (`NETWORK_MISMATCH`) | any | **LOW** | Pending review plus alert |
| INSIDE | VPN | yes | any | **LOW** | Pending review plus alert |
| OUTSIDE | OFFICE_LAN | yes (`NETWORK_MISMATCH`) | any | **LOW** | Pending review plus alert |
| INSIDE | any | `IMPOSSIBLE_TRAVEL` | any | **LOW** | Pending review plus alert |
| OUTSIDE | OTHER / VPN | n/a | n/a | n/a | Not in office: check-out or WFH as appropriate |

### 10.5 Manager review workflow

Each alert shows the employee, the time, the office, and **plain-language reasons**. For example: *"GPS placed you inside Bengaluru office, but the request came from a non-office network."*

- **Approve:** the session is credited and the day becomes WFO.
- **Reject:** the session is discarded, the day is recomputed (WFH if there was a WFH session, otherwise ABSENT), and the rejection counts towards the `INTEGRITY_RISK` outlier rule.

Both decisions require a note and are written to `audit_log`.

### 10.6 Honest limitations

- A browser **cannot detect mock-location apps** and cannot attest that the device is genuine. Someone determined, with their *own* registered phone, a GPS spoofer, **and** physical access to office Wi-Fi is, by definition, in the office.
- The system is designed to make cheating **costly, visible and reviewable**, not theoretically impossible. **Upgrade path:** a native client with OS mock-location detection and hardware attestation (Play Integrity / App Attest), and WebAuthn passkeys for biometric-bound pings.

---

## 11. Outlier detection

### 11.1 Approach: explainable rules plus one statistical check

We deliberately use **transparent rules** over a **rolling 30-day window** (working days only), not a black-box ML model. A manager must be able to say *why* someone was flagged, and the employee must be able to dispute it. All thresholds are configuration (`outlier.*` in `application.yml`).

| Rule | Flags when (defaults) | Severity |
|---|---|---|
| `FREQUENT_LATE` | Late on ≥ 5 working days | MEDIUM; HIGH at ≥ 10 |
| `FREQUENT_ABSENCE` | ABSENT on ≥ 3 working days | MEDIUM; HIGH at ≥ 6 |
| `LOW_OFFICE_PRESENCE` | WFO days < policy target (60%, i.e. 3 of 5) | MEDIUM; HIGH below 30% |
| `SHORT_HOURS` | Average verified WFO hours < 6 h (needs ≥ 5 WFO days) | MEDIUM |
| `INTEGRITY_RISK` | ≥ 2 rejected integrity alerts, or ≥ 3 LOW-trust events | HIGH |
| `TEAM_DEVIATION` | WFO % z-score against own team ≤ −2 (team of ≥ 5 people) | MEDIUM |

Each rule implements one interface: `Optional<OutlierFlag> evaluate(MemberStats stats, TeamStats team)`. A flag carries `rule`, `severity`, `observed`, `threshold` and a readable `reason`, for example *"Late on 7 of the last 22 working days (threshold: 5)"*. **Adding a rule means adding one class.** The detector picks it up through Spring's list injection.

### 11.2 Why a z-score in addition to fixed thresholds

Fixed thresholds miss context. In a team where everyone is at 80% WFO, someone at 45% is notable even if the policy floor is 40%. The z-score finds people who are **unusual relative to their own team**. A minimum team size of 5 is required, because statistics on 2 or 3 people are noise.

### 11.3 Computation

Outliers are computed **on demand per team** from `daily_attendance`, with SQL aggregates over at most about 50 members × 30 days. This is cheap and always fresh. At larger scale, a nightly job materialises them into a table (§15).

**Outliers are prompts for a conversation, not verdicts.** Leave is not modelled in v1, so an employee on approved leave may appear as `FREQUENT_ABSENCE`. The UI states this explicitly.

---

## 12. Security and privacy

### 12.1 Authentication

| Item | Design | Reason |
|---|---|---|
| Passwords | BCrypt, cost 12 | Industry standard, deliberately slow |
| Access token | **JWT (HS256), 15 min**, kept **in memory** in the SPA (not in localStorage) | Short-lived; not readable by persisted-storage XSS attacks |
| Refresh token | Opaque random value, **hashed (SHA-256) in the DB**, sent as an `HttpOnly; Secure; SameSite=Strict` cookie, **rotated on every use**, revoked on logout | Long sessions without long-lived bearer tokens. Reuse of a rotated token revokes the whole token family. |
| Brute force | Per-IP and per-account login rate limits; lockout after 5 failures for 15 minutes | Stops credential stuffing |
| Signing secret | Supplied from the environment (≥ 256-bit); the app refuses to start without it | No secrets in the repository |

### 12.2 Transport and HTTP hardening

- **TLS everywhere** (browsers only expose geolocation on HTTPS or localhost anyway).
- Nginx serves the SPA and proxies `/api` on the **same origin**, so there is **no CORS surface** in production.
- Security headers (bundled nginx): CSP (scripts, connections and workers `'self'` only; inline styles allowed; `frame-ancestors 'none'`), `X-Content-Type-Options`, `Referrer-Policy: no-referrer`, `Permissions-Policy` (geolocation for this origin only), COOP. HSTS belongs on the TLS terminator in front of it.
- **Client IP handling:** only the trusted reverse proxy may set `X-Forwarded-For`. Spring is configured to trust forwarded headers **only from internal proxy addresses**, and nginx **overwrites** (never appends) the header with the real peer address. Otherwise an attacker could forge their "office IP". Verified end to end: a forged header is ignored and the ping is flagged `NETWORK_MISMATCH`.
- All input is validated at the edge (Bean Validation), and all queries are parameterised (JPA).

### 12.3 Privacy by design

| Principle | Implementation |
|---|---|
| **Data minimisation** | Raw latitude and longitude are used **in memory** to evaluate the geofence and then discarded. We persist only the outcome: inside/outside, which office, distance in metres, accuracy. |
| **No WFH location** | For WFH we record only "outside all offices", never the home address. |
| **No background tracking** | Location is read only while the app is open and in use. |
| **Consent and transparency** | The employee page states what is collected, and a "What the system recorded" log shows every event stored about them (distance only). A formal consent screen is future work. |
| **Need-to-know access** | Managers see only their team; leadership sees aggregates (§13). |
| **Retention** | Intended policy: events 13 months, daily records for reporting. The purge job is future work (§19). |

### 12.4 Demo mode safety

The simulator overrides location and network so reviewers can test scenarios remotely. It works through an `X-Demo-Client-Ip` header that is honoured **only** when the `demo` Spring profile is active. The application **refuses to start** if `demo` is combined with the `prod` profile, and the UI always shows a "Demo mode" indicator in the header (a full-width strip on phones).

---

## 13. Role-based access and data scoping

Authorisation happens at **two layers**:

1. **Coarse (role):** `@PreAuthorize("hasRole('MANAGER')")` on endpoints.
2. **Fine (data scope):** `AccessPolicy` is called by services before *every* read of another person's or team's data.

```java
// org/AccessPolicy.java (illustrative)
public void assertCanViewTeam(CurrentUser viewer, UUID teamId) {
    boolean allowed = switch (viewer.role()) {
        case LEADERSHIP -> true;                                      // aggregates only
        case MANAGER    -> teamRepository.isManagedBy(teamId, viewer.id());
        case EMPLOYEE   -> false;
    };
    if (!allowed) throw new ForbiddenException("Not permitted to view this team");
}
```

| Endpoint family | EMPLOYEE | MANAGER | LEADERSHIP |
|---|---|---|---|
| `/attendance/**` (own) | ✅ | ✅ | ✅ |
| `/teams/{id}/**` (member detail) | ❌ | ✅ own teams only | ❌ (individuals hidden) |
| `/integrity-alerts/**`, device approvals | ❌ | ✅ own teams only | ❌ |
| `/analytics/org/**` (aggregates) | ❌ | ❌ | ✅ |

Managers and leadership have no team or line manager in this model, so their own flagged check-ins and new devices have no reviewer in v1; production would route them to the next level (e.g. leadership or an HR admin).

Integration tests prove the negative cases: a manager requesting another team's data gets **403**, and an employee calling manager APIs gets **403**.

---

## 14. API overview

The base path is `/api/v1`. All endpoints require a JWT except `/auth/login`, `/auth/refresh` and `/auth/logout` (which use the refresh cookie), plus the public health check (`/actuator/health`) and Swagger UI / OpenAPI docs. The full contract is in Swagger UI.

| Method | Path | Role | Purpose |
|---|---|---|---|
| POST | `/auth/login` | public | Email/password → access token plus refresh cookie |
| POST | `/auth/refresh` | cookie | Rotate refresh token, issue new access token |
| POST | `/auth/logout` | cookie | Revoke refresh token |
| GET | `/me` | any | Profile, role, team, home office, managed teams |
| POST | `/devices` | any | Register this browser's public key (idempotent) |
| GET | `/devices/me` | any | My devices and their status |
| GET | `/teams/{id}/devices/pending` | MANAGER | Devices awaiting approval |
| POST | `/devices/{id}/approve` · `/reject` | MANAGER | Decide on a device (audited) |
| POST | `/attendance/challenge` | any | Get a single-use nonce |
| POST | `/attendance/ping` | any | Signed `PRESENCE` / `START_WFH` / `END_DAY` |
| GET | `/attendance/me/today` | any | Today's status, session, trust level |
| GET | `/attendance/me/history?from&to` | any | Daily records and personal stats |
| GET | `/attendance/me/events` | any | Transparency log: what was recorded about my pings (no coordinates) |
| GET | `/offices` | any | Office names and geofences (for UI hints only; the server still decides) |
| GET | `/teams/{id}/summary?date` | MANAGER | Today's board: WFO, WFH, absent, late, pending counts |
| GET | `/teams/{id}/members?from&to` | MANAGER | Per-member stats table |
| GET | `/teams/{id}/members/{userId}/history` | MANAGER | Individual drill-down |
| GET | `/teams/{id}/trend?days=30` | MANAGER | Daily WFO/WFH/absent series |
| GET | `/teams/{id}/outliers` | MANAGER | Flags with reasons |
| GET | `/teams/{id}/integrity-alerts?status=OPEN` | MANAGER | Review queue |
| POST | `/integrity-alerts/{id}/resolve` | MANAGER | `{ decision: APPROVE \| REJECT, note }` |
| GET | `/analytics/org/overview?from&to` | LEADERSHIP | KPIs: WFO %, compliance %, absence %, late % |
| GET | `/analytics/org/trend?weeks=12` | LEADERSHIP | Weekly trend: `weeks` weekly buckets (clamped to 4–52), the last being the current (partial) week |
| GET | `/analytics/org/teams` | LEADERSHIP | Team comparison (WFO %, compliance, outlier count) |
| GET | `/analytics/org/offices` | LEADERSHIP | Office utilisation against capacity |
| GET | `/demo/scenarios` | any (demo profile only) | Simulator scenarios; the endpoint does not exist outside demo mode |
| POST | `/demo/reset-my-day` | any (demo profile only) | Clear the caller's attendance for today |

**Errors** always use `application/problem+json`:

```json
{ "type": "about:blank", "title": "Forbidden", "status": 403,
  "detail": "Not permitted to view this team", "code": "FORBIDDEN" }
```

---

## 15. Scalability and performance

### 15.1 Load estimate

Assume **100,000 employees**, 60% in-office on a given day, with the app open about 1 hour a day in total and heartbeats every 5 minutes. That is roughly **12 pings per user per day**, so **1.2 million pings a day**, with a morning arrival peak of about **150–300 requests per second**. A small cluster handles this comfortably.

### 15.2 What makes it scale

| Technique | Detail |
|---|---|
| **Stateless API** | No server sessions; JWT plus database-stored nonces mean any instance can serve any request. Scale horizontally behind a load balancer. |
| **Cheap heartbeat writes** | A heartbeat writes only the caller's own rows, by primary key: the session `UPDATE` (optimistic locking), the device's last-ping state and that day's `daily_attendance` row. Events are written only on state changes. |
| **Read model** | Dashboards query `daily_attendance` (one row per user per day), not raw events. |
| **Indexes** | `daily_attendance` PK `(user_id, work_date)` plus `(work_date)`; `attendance_session (user_id, work_date)`; `attendance_event (user_id, occurred_at)`; `integrity_alert (team_id, status)` and `(user_id, created_at)`; `app_user (team_id)` |
| **Caching** | Leadership aggregates are cached for 5 minutes (Caffeine). They change slowly and are the most expensive queries. |
| **Bounded lists** | Member lists and histories are bounded by a date window and team size; the event log returns the latest entries. |
| **Set-based jobs** | The end-of-day job uses set-based `INSERT … ON CONFLICT` per office, not per-user loops. |

### 15.3 Growth path (not built in v1, designed for)

1. **Several instances:** ShedLock for the scheduled job; Bucket4j and the cache backed by Redis.
2. **Heavy reads:** route analytics to a **Postgres read replica**.
3. **Event volume:** **partition `attendance_event` by month**, which also makes retention purges cheap (drop old partitions).
4. **Bursty ingestion:** put a queue (Kafka/SQS) between ping intake and session processing.
5. **Multi-region / multi-tenant:** shard by organisation or region; offices already carry their own time zone.
6. **Pagination:** page member lists, histories and the event log once teams and date windows grow.

---

## 16. Observability and operations

- **Health:** Spring Boot Actuator `/actuator/health` (liveness and readiness) for container orchestration.
- **Metrics:** Micrometer counters `hybridtrack.pings.accepted{outcome,trust}`, `hybridtrack.pings.rejected{reason}` and `hybridtrack.integrity.alerts.raised{signal}`, plus HTTP latency. A sudden spike in `rejected{INVALID_SIGNATURE}` is itself a security signal. Actuator is not proxied by nginx, so it stays internal.
- **Logs:** every line carries a per-request correlation ID (`RequestIdFilter`, MDC, echoed as `X-Request-Id`). **No coordinates or tokens in logs.**
- **Configuration:** 12-factor; every environment-specific value comes from env vars (see `.env.example`).
- **Local run:** `docker compose up`. The demo profile seeds data so the dashboards are populated immediately.
- **CI:** GitHub Actions runs `mvn verify` (unit plus Testcontainers integration tests), the frontend lint, type-check and build, and both Docker image builds on every pull request and every push to main.

---

## 17. Testing strategy

| Level | What | Tools |
|---|---|---|
| **Domain unit tests** (most tests) | `GeoFence` (distances, hysteresis edges; parameterised), `TrustEvaluator` (every row of §10.4, one test per row), `DailyStatusCalculator` (precedence, lateness across time zones), each outlier rule, `SignatureVerifier` (valid, tampered, wrong key), `IpRangeMatcher` (parameterised) | JUnit 5, AssertJ; fixed `Clock` |
| **Integration tests** | Signed ping end-to-end; **replayed nonce rejected**; **unsigned ping rejected**; spoofed GPS from a non-office IP becomes LOW plus an alert; manager **cannot** read another team (403); employee **cannot** call manager APIs (403) | Spring Boot Test, **Testcontainers (real PostgreSQL)**, MockMvc |
| **Frontend** | Lint, type-check and production build in CI; every simulator scenario run end to end with real WebCrypto signatures, and each dashboard checked in headless Chrome | `tsc`, oxlint, Vite |

The domain/service split exists so that **every business rule can be tested in milliseconds without Spring or a database**.

---

## 18. Decision log: trade-offs at a glance

Short decision records for the key choices are in [`docs/adr/`](adr/README.md).

| # | Decision | Chosen | Main alternative | Why | Cost we accept |
|---|---|---|---|---|---|
| D1 | Client platform | **PWA** | Native apps | One codebase, instant distribution, meets the PRD | No background geofencing, no mock-location detection |
| D2 | Who decides WFO | **Server** | Client reports status | The client cannot be trusted | Slightly more server work per ping |
| D3 | Proof of presence | **GPS + office network** (two factors) | GPS only | GPS alone is trivially spoofed | Needs office egress IPs to be configured; mobile-data users go to review in strict offices |
| D4 | Ambiguous evidence | **Flag for manager review** | Auto-reject | False accusations are costly; humans have context | Managers have a small review workload |
| D5 | Device binding | **WebCrypto non-extractable key + signed nonces** | Device fingerprinting; WebAuthn | Strong against buddy punching and scripts, no extra hardware, little code | Lost or replaced phone needs manager re-approval; weaker than hardware attestation |
| D6 | Location storage | **Store outcome only, discard coordinates** | Store raw coordinates | Privacy and legal exposure; coordinates are not needed after evaluation | Cannot re-evaluate past pings against a moved geofence |
| D7 | Hours calculation | **Verified presence span** | Check-in to check-out | Defeats "check in and leave" | Under-counts hours for people who never reopen the app; addressed with outlier context |
| D8 | Data model | **Event log + sessions + daily read model** (light CQRS) | Single attendance table | Auditability, fast dashboards, rebuildable | Three tables to keep consistent (one service owns all writes) |
| D9 | Outlier method | **Explainable rules + team z-score** | ML anomaly detection | Explainable, disputable, no training data needed | Less adaptive; thresholds need tuning |
| D10 | Code organisation | **Package by feature + pure domain layer** | Package by layer | Isolated features, parallel work, easy testing | Slight duplication across features |
| D11 | Auth tokens | **Short JWT in memory + rotating HttpOnly refresh cookie** | Long-lived JWT in localStorage | Limits XSS and token-theft damage | More moving parts (refresh endpoint, token table) |
| D12 | Database | **PostgreSQL** | MongoDB / MySQL | Relational reporting, JSONB, partitioning, mature | Needs schema migrations (Flyway handles them) |
| D13 | Schema management | **Flyway** | Hibernate auto-DDL | Reviewable, versioned, production-safe | Migrations are written by hand |
| D14 | Leadership visibility | **Aggregates only** | Full individual drill-down | Need-to-know privacy; reduces surveillance concerns | Leadership must go through managers for individual cases |
| D15 | Outlier computation | **On demand per team** | Nightly materialised table | Always fresh, simpler for v1 | Recomputed per request (cheap at team size; cached later) |
| D16 | Cross-aggregate foreign keys | **Ids, not JPA associations; FKs `DEFERRABLE INITIALLY DEFERRED`** | `@ManyToOne` everywhere | Aggregates stay independent; with batched inserts Hibernate cannot order unrelated tables, so the database checks the keys at commit | Integrity errors surface at commit instead of at the statement |
| D17 | "Absent" colour | **Neutral grey** | A 4th palette hue (yellow) | Yellow next to orange (WFH) failed the colour-separation check; absence means "no attendance" | One status is shown without a hue (always with a label/legend) |
| D18 | Automatic pings in demo mode | **Follow the simulator only** | Also ping from real GPS | A reviewer's real location must not interfere with the scenario they try | Demo auto-pings start once a scenario is chosen |

---

## 19. Known limitations and future work

| Area | Limitation today | Next step |
|---|---|---|
| Background check-in | Only while the app is open | Native client with OS geofencing; web push reminders at arrival time |
| Device trust | No hardware attestation or mock-location detection | Play Integrity / App Attest; WebAuthn passkeys |
| Identity | Local accounts | SSO via OIDC (Azure AD / Okta). Spring Security resource-server makes this a configuration change. |
| Leave and holidays | Not modelled; may inflate absences | HRMS integration; per-office holiday calendar |
| Office admin | Geofences managed through migrations and configuration | Admin console with audited geofence edits |
| Notifications | None | Email or Teams digests of outliers and pending reviews for managers |
| Retention | Policy defined, purge not automated | Monthly partition drop job |
| Scale-out extras | Single-instance cache and rate limits | Redis, ShedLock, read replica (§15.3) |
| Accessibility and i18n | Basic responsive design | WCAG 2.1 AA audit; localisation |
| Reviewer for managers and leaders | Managers and leadership have no team or line manager, so their own flagged check-ins and new devices have no reviewer in v1 | Route them to the next level (e.g. leadership or an HR admin) |

---

## 20. Glossary

| Term | Meaning |
|---|---|
| **Geofence** | A circular boundary (centre plus radius) around an office |
| **Hysteresis** | Different thresholds for entering and exiting, which prevents flip-flopping at the boundary |
| **Egress IP / CIDR** | The public IP range that office network traffic appears to come from, e.g. `203.0.113.0/24` |
| **Nonce** | A random, single-use value that makes each signed request unique, which prevents replay |
| **Non-extractable key** | A WebCrypto private key that the browser can use for signing but never exposes, even to JavaScript |
| **Trust level** | HIGH / MEDIUM / LOW confidence in a presence claim, derived from independent signals |
| **Read model** | A table shaped for fast reads (dashboards), derived from the write-side data |
| **Buddy punching** | A colleague recording attendance on someone else's behalf |
| **Outlier** | An employee whose attendance pattern breaks a rule or deviates strongly from their team |
