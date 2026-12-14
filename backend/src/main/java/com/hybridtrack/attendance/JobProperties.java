package com.hybridtrack.attendance;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "hybridtrack.jobs")
public record JobProperties(String endOfDayCron, int catchUpDays) {
}
