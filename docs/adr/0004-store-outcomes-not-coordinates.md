# 0004. Store the outcome of a location check, never the coordinates

**Status:** Accepted

## Context
A history of employees' precise locations, including their homes, is sensitive personal data with legal
exposure, and the product does not need it after the check has run.

## Decision
Coordinates are used **in memory** to evaluate the geofence and are then discarded. We persist only the outcome:
which office, the distance in metres, accuracy, network type, trust level and risk signals. For WFH we record only
"outside every office". Checks that seem to need history are designed without it:

- **Impossible travel** compares two distances-to-office (a triangle-inequality lower bound) and the time between them.
- **Identical repeated coordinates** compare a device-salted hash, not the coordinates.

Employees can see everything stored about them on their page.

## Consequences
- Much smaller privacy and breach impact; easier to justify to employees and works councils.
- Past pings cannot be re-evaluated if a geofence moves, and the impossible-travel check is a lower bound.
