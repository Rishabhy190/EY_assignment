package com.hybridtrack.attendance;

import java.util.UUID;

/** A user's attendance counts over a period of working days (from the daily read model). */
public record AttendanceTotals(UUID userId, UUID teamId, int recordedDays, int wfoDays, int wfhDays, int absentDays,
                               int pendingDays, int lateDays, long wfoMinutes, int wfoDaysWithHours) {

    public static AttendanceTotals empty(UUID userId, UUID teamId) {
        return new AttendanceTotals(userId, teamId, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    public double wfoPct() {
        return recordedDays == 0 ? 0 : 100.0 * wfoDays / recordedDays;
    }

    public double absencePct() {
        return recordedDays == 0 ? 0 : 100.0 * absentDays / recordedDays;
    }

    public double latePct() {
        int workedDays = recordedDays - absentDays;
        return workedDays <= 0 ? 0 : 100.0 * lateDays / workedDays;
    }

    /** Average verified hours on office days; null when there is no data. */
    public Double avgWfoHours() {
        return wfoDaysWithHours == 0 ? null : wfoMinutes / 60.0 / wfoDaysWithHours;
    }
}
