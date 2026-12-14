package com.hybridtrack.attendance;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/**
 * Operational and security metrics for the ping pipeline (exposed at /actuator/metrics).
 *
 * <p>{@code hybridtrack.pings.accepted{outcome,trust}} shows normal traffic; {@code
 * hybridtrack.pings.rejected{reason}} is a security signal: a spike in INVALID_SIGNATURE or
 * INVALID_CHALLENGE means someone is scripting or replaying requests.
 */
@Component
public class PingMetrics {

    private final MeterRegistry registry;

    public PingMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    void accepted(AttendanceService.PingResult result) {
        Counter.builder("hybridtrack.pings.accepted")
                .description("Pings that passed verification, by outcome and trust level")
                .tag("outcome", result.outcome().name())
                .tag("trust", result.trustLevel() == null ? "NONE" : result.trustLevel().name())
                .register(registry)
                .increment();
    }

    void rejected(String reason) {
        Counter.builder("hybridtrack.pings.rejected")
                .description("Pings refused before or during verification, by reason code")
                .tag("reason", reason)
                .register(registry)
                .increment();
    }
}
