package com.hybridtrack.outlier.domain;

import java.util.UUID;

/** Everything an outlier rule may look at for one team member over the window. */
public record MemberStats(UUID userId, String name, int recordedDays, int wfoDays, int wfhDays, int absentDays,
                          int lateDays, long wfoMinutes, int wfoDaysWithHours, long alertsRaised, long alertsRejected) {

    public double wfoPct() {
        return recordedDays == 0 ? 0 : 100.0 * wfoDays / recordedDays;
    }

    public Double avgWfoHours() {
        return wfoDaysWithHours == 0 ? null : wfoMinutes / 60.0 / wfoDaysWithHours;
    }
}
