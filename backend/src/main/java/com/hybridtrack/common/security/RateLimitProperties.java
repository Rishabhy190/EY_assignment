package com.hybridtrack.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "hybridtrack.rate-limit")
public record RateLimitProperties(int loginsPerMinute, int pingsPerMinute) {
}
