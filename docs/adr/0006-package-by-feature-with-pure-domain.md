# 0006. Package by feature, with a framework-free domain layer

**Status:** Accepted

## Context
The codebase must be easy for a new contributor to navigate, safe to change during a review, and quick to test.

## Decision
- Code is grouped by **business capability** (`org`, `office`, `auth`, `device`, `attendance`, `integrity`,
  `analytics`, `outlier`, `demo`, plus `common`), not by technical layer.
- Each feature's **`domain/`** package is pure Java: geofence maths, trust evaluation, plausibility checks, daily
  status, outlier rules. No database, and time comes from an injected `Clock`. It is framework-free except for the
  outlier rules, which are `@Component` beans so that Spring's list injection picks up a new rule; their logic is
  still unit-tested without a Spring context.
- Controllers translate HTTP; services own transactions and call `AccessPolicy` before touching someone else's
  data; features talk to each other through services, never through another feature's repository.
- Thresholds and policy live in `application.yml` (`@ConfigurationProperties` records).

## Consequences
- A business-rule change is usually one domain class plus its unit test (milliseconds, no Spring context).
- New outlier rules are one `@Component` implementing `OutlierRule`; nothing else changes.
- Slight duplication of small DTOs across features, accepted for isolation.
