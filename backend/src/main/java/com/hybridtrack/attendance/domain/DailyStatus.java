package com.hybridtrack.attendance.domain;

public enum DailyStatus {
    WFO,
    WFH,
    /** Office presence claimed, but every office session is awaiting manager review. */
    PENDING_REVIEW,
    ABSENT
}
