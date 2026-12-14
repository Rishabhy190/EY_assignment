package com.hybridtrack.attendance.domain;

/** Whether a session's office-presence claim needed (and got) a manager decision. */
public enum ReviewStatus {
    NOT_REQUIRED,
    PENDING,
    APPROVED,
    REJECTED;

    /** A session counts towards attendance unless it is awaiting review or was rejected. */
    public boolean isCredited() {
        return this == NOT_REQUIRED || this == APPROVED;
    }
}
