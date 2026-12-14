package com.hybridtrack.device;

public enum DeviceStatus {
    /** May sign attendance pings. At most one per user (enforced by a partial unique index). */
    ACTIVE,
    /** Waiting for the line manager: second device, or an installation shared with another user. */
    PENDING_APPROVAL,
    REJECTED,
    /** Replaced by a newer approved device. */
    REVOKED
}
