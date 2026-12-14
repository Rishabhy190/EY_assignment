package com.hybridtrack.common.config;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Organisation-wide hybrid-work policy. */
@ConfigurationProperties(prefix = "hybridtrack.policy")
public record PolicyProperties(int wfoTargetPct, Set<DayOfWeek> workingDays) {

    public boolean isWorkingDay(LocalDate date) {
        return workingDays.contains(date.getDayOfWeek());
    }
}
