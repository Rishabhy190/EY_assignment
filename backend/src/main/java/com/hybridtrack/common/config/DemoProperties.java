package com.hybridtrack.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Demo mode lets reviewers simulate locations and networks. It must never be enabled in production
 * (enforced by {@code DemoSafetyGuard}).
 */
@ConfigurationProperties(prefix = "hybridtrack.demo")
public record DemoProperties(boolean enabled) {
}
