# Architecture Decision Records

Short records of the decisions that shape HybridTrack. Each one states the context, the decision and what we
accept in return. The full reasoning, diagrams and the complete trade-off log (D1–D18) are in
[../DESIGN.md](../DESIGN.md).

| # | Decision | Status |
|---|---|---|
| [0001](0001-server-decides-presence-with-two-factor-evidence.md) | The server decides presence from two independent signals (GPS + office network) | Accepted |
| [0002](0002-device-binding-with-non-extractable-webcrypto-keys.md) | Bind attendance to a device with a non-extractable WebCrypto key and signed nonces | Accepted |
| [0003](0003-flag-for-review-instead-of-auto-reject.md) | Ambiguous evidence goes to manager review, never auto-rejection | Accepted |
| [0004](0004-store-outcomes-not-coordinates.md) | Store the outcome of a location check, never the coordinates | Accepted |
| [0005](0005-event-log-sessions-and-daily-read-model.md) | Three attendance tables: event log, sessions, daily read model | Accepted |
| [0006](0006-package-by-feature-with-pure-domain.md) | Package by feature, with a framework-free `domain/` per feature | Accepted |
| [0007](0007-pwa-over-native-apps.md) | Deliver a PWA rather than native apps | Accepted |
