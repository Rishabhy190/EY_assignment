package com.hybridtrack.attendance.domain;

public enum EventType {
    CHECK_IN,
    CHECK_OUT,
    WFH_START,
    DAY_END,
    /** A ping refused before processing (bad nonce or signature). Kept for security monitoring. */
    REJECTED_PING
}
