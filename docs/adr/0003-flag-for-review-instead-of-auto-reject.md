# 0003. Ambiguous evidence goes to manager review

**Status:** Accepted

## Context
Every anti-cheat check has false positives: GPS drift near the boundary, a phone that fell back to mobile data,
a laptop on VPN by habit. Wrongly marking an honest employee absent destroys trust in the system.

## Decision
Evidence is scored into **HIGH / MEDIUM / LOW** trust. Hard signals (network mismatch, VPN, impossible travel)
make a check-in LOW; a shared device is caught earlier, at device registration, and needs manager approval. LOW check-ins are **recorded but not credited**: the day shows *Pending
review*, and an integrity alert with **plain-language reasons** goes to the manager. The manager approves (the day
becomes WFO) or rejects it, always with a note, and the decision is audited. Soft signals (clock skew,
1 m accuracy, identical repeated coordinates) only lower HIGH to MEDIUM.

## Consequences
- Nobody is penalised by an algorithm alone; the manager's context decides.
- Managers have a small review workload, kept small by crediting HIGH and MEDIUM automatically.
- Repeated rejections feed the `INTEGRITY_RISK` outlier rule, so patterns stay visible.
