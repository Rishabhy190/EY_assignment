package com.hybridtrack.common.config;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Organisation-wide hybrid-work policy. */
@ConfigurationProperties(prefix = "hybridtrack.policy")
public record PolicyProperties(int wfoTargetPct, Set<DayOfWeek> workingDays, String reportingTimezone) {

    public boolean isWorkingDay(LocalDate date) {
        return workingDays.contains(date.getDayOfWeek());
    }

    /** "Today" for organisation-level reporting. */
    public LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(ZoneId.of(reportingTimezone)));
    }
}
