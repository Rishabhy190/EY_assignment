# 0005. Three attendance tables: event log, sessions, daily read model

**Status:** Accepted

## Context
Three different needs pull in different directions: an audit trail that is never rewritten, a cheap write path
for frequent heartbeats, and dashboards that must aggregate months of data quickly.

## Decision
A light CQRS split, with one service owning all writes:

| Table | Role |
|---|---|
| `attendance_event` | Append-only (`@Immutable`) record of every accepted, flagged or rejected attempt |
| `attendance_session` | Working state of a continuous WFO/WFH stint; a heartbeat writes only the caller's own rows by primary key (the session `UPDATE` with optimistic locking, the device's last-ping state and that day's `daily_attendance` row); events are written only on state changes |
| `daily_attendance` | One row per person per day (status, first in, last out, minutes, late), rebuilt by the pure `DailyStatusCalculator` and finalised by the end-of-day job |

Dashboards and outlier detection read only `daily_attendance`. The end-of-day job marks absentees with one
set-based `INSERT … ON CONFLICT DO NOTHING` and is idempotent, so it can safely re-run and catch up.

## Consequences
- Auditable, fast dashboards; the daily table can be rebuilt from sessions at any time.
- Three tables to keep consistent; the aggregates reference each other by id, so cross-table foreign keys are
  checked at commit (`DEFERRABLE INITIALLY DEFERRED`, migrations V3/V4).
