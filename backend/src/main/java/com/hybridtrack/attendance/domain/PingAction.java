package com.hybridtrack.attendance.domain;

public enum PingAction {
    /** Sent when the app opens and every few minutes while open: drives automatic check-in/out. */
    PRESENCE,
    /** Employee explicitly starts a WFH day (only allowed outside every office geofence). */
    START_WFH,
    /** Employee ends their working day: closes any open session. */
    END_DAY
}
