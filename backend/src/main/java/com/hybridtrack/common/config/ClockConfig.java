package com.hybridtrack.common.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * All code obtains "now" from an injected {@link Clock}, never from {@code Instant.now()} directly,
 * so tests can freeze time and time-zone logic stays explicit.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
