package com.hybridtrack.outlier;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Outlier thresholds (DESIGN.md §11). All are configuration so policy owners can tune them. */
@ConfigurationProperties(prefix = "hybridtrack.outlier")
public record OutlierProperties(int windowDays, int lateDays, int lateDaysHigh, int absentDays, int absentDaysHigh,
                                double lowPresenceHighBelowPct, double shortHours, int shortHoursMinDays,
                                int integrityRejectedAlerts, int integrityRaisedAlerts, double zScoreThreshold,
                                int minTeamSize, int minRecordedDays) {
}
