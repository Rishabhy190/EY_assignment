package com.hybridtrack.integrity.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class PlausibilityChecksTest {

    private static final Instant NOW = Instant.parse("2026-12-15T04:00:00Z");

    @Test
    void clockSkewBeyondToleranceIsDetected() {
        Duration tolerance = Duration.ofMinutes(5);
        assertThat(PlausibilityChecks.isClockSkewed(NOW.minusSeconds(299), NOW, tolerance)).isFalse();
        assertThat(PlausibilityChecks.isClockSkewed(NOW.minusSeconds(301), NOW, tolerance)).isTrue();
        assertThat(PlausibilityChecks.isClockSkewed(NOW.plusSeconds(600), NOW, tolerance)).isTrue();
    }

    @Test
    void perfectAccuracyIsSuspicious() {
        assertThat(PlausibilityChecks.isSuspiciouslyAccurate(1.0, 2)).isTrue();
        assertThat(PlausibilityChecks.isSuspiciouslyAccurate(12.0, 2)).isFalse();
    }

    @Test
    void teleportingFromHomeToOfficeIsImpossibleTravel() {
        // previous ping 15 km from the office, now inside it 30 seconds later => >= 1800 km/h
        assertThat(PlausibilityChecks.isImpossibleTravel(50, 15_000, Duration.ofSeconds(30), 200)).isTrue();
    }

    @Test
    void commutingAtRealisticSpeedIsFine() {
        // 15 km in 40 minutes = 22.5 km/h
        assertThat(PlausibilityChecks.isImpossibleTravel(50, 15_000, Duration.ofMinutes(40), 200)).isFalse();
    }

    @Test
    void gpsJitterIsBelowTheNoiseFloor() {
        // 300 m jump in one second would be 1080 km/h, but it is within GPS noise
        assertThat(PlausibilityChecks.isImpossibleTravel(400, 100, Duration.ofSeconds(1), 200)).isFalse();
    }
}
