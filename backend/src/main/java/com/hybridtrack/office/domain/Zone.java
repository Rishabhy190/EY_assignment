package com.hybridtrack.office.domain;

/** Where a point lies relative to a geofence, including the hysteresis band. */
public enum Zone {
    /** Within the radius: eligible for check-in. */
    INSIDE,
    /** Between radius and radius + exit buffer: keeps the current state (prevents flip-flopping). */
    BOUNDARY,
    /** Beyond radius + exit buffer: an open office session is checked out. */
    OUTSIDE
}
