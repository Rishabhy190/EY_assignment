-- HybridTrack schema v1.
-- Conventions: UUID primary keys, timestamps stored as timestamptz (UTC), enums stored as text
-- with CHECK constraints so that the database itself rejects invalid states.

-- ---------------------------------------------------------------------------
-- Offices and their networks (reference data, predefined per the PRD)
-- ---------------------------------------------------------------------------
create table office (
    id               uuid primary key,
    name             varchar(100)     not null unique,
    latitude         double precision not null,
    longitude        double precision not null,
    radius_m         integer          not null check (radius_m > 0),
    timezone         varchar(50)      not null,
    work_start       time             not null,
    grace_minutes    integer          not null default 15,
    capacity         integer          not null check (capacity > 0),
    network_required boolean          not null default true
);

-- Public egress ranges. OFFICE_LAN proves physical presence; VPN explicitly does NOT.
create table office_network (
    id        uuid primary key,
    office_id uuid references office (id),          -- null for org-wide VPN ranges
    cidr      varchar(50)  not null,
    type      varchar(20)  not null check (type in ('OFFICE_LAN', 'VPN')),
    label     varchar(100) not null
);

-- ---------------------------------------------------------------------------
-- Organisation
-- ---------------------------------------------------------------------------
create table app_user (
    id             uuid primary key,
    email          varchar(255) not null unique,
    password_hash  varchar(100) not null,
    full_name      varchar(150) not null,
    role           varchar(20)  not null check (role in ('EMPLOYEE', 'MANAGER', 'LEADERSHIP')),
    team_id        uuid,
    home_office_id uuid         not null references office (id),
    failed_logins  integer      not null default 0,
    locked_until   timestamptz,
    created_at     timestamptz  not null
);

create table team (
    id         uuid primary key,
    name       varchar(100) not null unique,
    manager_id uuid references app_user (id)
);

alter table app_user add constraint fk_user_team foreign key (team_id) references team (id);
create index idx_user_team on app_user (team_id);
create index idx_team_manager on team (manager_id);

-- ---------------------------------------------------------------------------
-- Authentication
-- ---------------------------------------------------------------------------
create table refresh_token (
    id         uuid primary key,
    user_id    uuid        not null references app_user (id),
    token_hash varchar(64) not null unique,             -- SHA-256 hex; raw token is never stored
    family_id  uuid        not null,                    -- rotation chain; reuse revokes the family
    expires_at timestamptz not null,
    revoked    boolean     not null default false,
    created_at timestamptz not null
);
create index idx_refresh_family on refresh_token (family_id);

-- ---------------------------------------------------------------------------
-- Devices (anti buddy-punching): one ACTIVE device per user
-- ---------------------------------------------------------------------------
create table device (
    id                   uuid primary key,
    user_id              uuid         not null references app_user (id),
    public_key           text         not null,         -- ECDSA P-256, SPKI, base64
    installation_id      varchar(64)  not null,
    label                varchar(100) not null,
    status               varchar(20)  not null check (status in ('ACTIVE', 'PENDING_APPROVAL', 'REJECTED', 'REVOKED')),
    shared_installation  boolean      not null default false,
    created_at           timestamptz  not null,
    decided_by           uuid references app_user (id),
    decided_at           timestamptz,
    -- last-ping plausibility state (overwritten on each ping; never a location history)
    last_ping_at         timestamptz,
    last_ping_office_id  uuid references office (id),
    last_ping_distance_m integer,
    last_location_hash   varchar(64),
    static_repeat_count  integer      not null default 0
);
create index idx_device_user on device (user_id);
create index idx_device_installation on device (installation_id);
create unique index uq_device_one_active_per_user on device (user_id) where status = 'ACTIVE';

create table ping_nonce (
    nonce      varchar(64) primary key,
    user_id    uuid        not null references app_user (id),
    expires_at timestamptz not null
);

-- ---------------------------------------------------------------------------
-- Attendance: sessions (working state), events (append-only audit trail),
-- daily_attendance (read model for dashboards)
-- ---------------------------------------------------------------------------
create table attendance_session (
    id               uuid primary key,
    user_id          uuid        not null references app_user (id),
    work_date        date        not null,
    mode             varchar(10) not null check (mode in ('WFO', 'WFH')),
    office_id        uuid references office (id),
    started_at       timestamptz not null,
    last_verified_at timestamptz not null,
    ended_at         timestamptz,
    trust_level      varchar(10) check (trust_level in ('HIGH', 'MEDIUM', 'LOW')),
    review_status    varchar(20) not null check (review_status in ('NOT_REQUIRED', 'PENDING', 'APPROVED', 'REJECTED')),
    version          bigint      not null default 0
);
create index idx_session_user_date on attendance_session (user_id, work_date);
-- at most one open session per user per mode (guards against concurrent duplicate check-ins)
create unique index uq_session_one_open on attendance_session (user_id, mode) where ended_at is null;

create table attendance_event (
    id           uuid primary key,
    user_id      uuid        not null references app_user (id),
    device_id    uuid references device (id),
    session_id   uuid references attendance_session (id),
    type         varchar(20) not null,
    occurred_at  timestamptz not null,                  -- server time, never client time
    office_id    uuid references office (id),
    network      varchar(20),
    distance_m   integer,                               -- distance to nearest office; raw coordinates are NOT stored
    accuracy_m   integer,
    trust_level  varchar(10),
    risk_signals jsonb       not null default '[]',
    detail       varchar(255)
);
create index idx_event_user_time on attendance_event (user_id, occurred_at);

create table daily_attendance (
    user_id        uuid        not null references app_user (id),
    work_date      date        not null,
    status         varchar(20) not null check (status in ('WFO', 'WFH', 'PENDING_REVIEW', 'ABSENT')),
    first_check_in timestamptz,
    last_check_out timestamptz,
    worked_minutes integer,
    late           boolean     not null default false,
    office_id      uuid references office (id),
    updated_at     timestamptz not null,
    primary key (user_id, work_date)
);
create index idx_daily_date on daily_attendance (work_date);

-- ---------------------------------------------------------------------------
-- Integrity review queue
-- ---------------------------------------------------------------------------
create table integrity_alert (
    id              uuid primary key,
    user_id         uuid        not null references app_user (id),
    team_id         uuid references team (id),
    session_id      uuid references attendance_session (id),
    event_id        uuid        not null references attendance_event (id),
    signals         jsonb       not null,
    reasons         jsonb       not null,
    status          varchar(20) not null check (status in ('OPEN', 'APPROVED', 'REJECTED')),
    created_at      timestamptz not null,
    resolved_by     uuid references app_user (id),
    resolved_at     timestamptz,
    resolution_note varchar(500)
);
create index idx_alert_team_status on integrity_alert (team_id, status);
create index idx_alert_user on integrity_alert (user_id, created_at);

-- ---------------------------------------------------------------------------
-- Audit log: who did what, to what, when and why
-- ---------------------------------------------------------------------------
create table audit_log (
    id          uuid primary key,
    actor_id    uuid references app_user (id),
    action      varchar(50)  not null,
    target_type varchar(50)  not null,
    target_id   varchar(64),
    detail      varchar(1000),
    occurred_at timestamptz  not null
);
create index idx_audit_target on audit_log (target_type, target_id);
