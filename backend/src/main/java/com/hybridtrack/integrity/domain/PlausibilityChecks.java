package com.hybridtrack.integrity.domain;

import java.time.Duration;
import java.time.Instant;

/** Pure plausibility checks that feed {@link RiskSignal}s. */
public final class PlausibilityChecks {

    /** Movements smaller than this are within GPS noise and never count as "impossible travel". */
    static final double TRAVEL_NOISE_FLOOR_M = 1_000;

    private PlausibilityChecks() {
    }

    public static boolean isClockSkewed(Instant clientTime, Instant serverTime, Duration tolerance) {
        return Duration.between(clientTime, serverTime).abs().compareTo(tolerance) > 0;
    }

    /** Real phones rarely report sub-2 m accuracy; spoofing tools often report a perfect value. */
    public static boolean isSuspiciouslyAccurate(double accuracyM, double thresholdM) {
        return accuracyM < thresholdM;
    }

    /**
     * Impossible-travel check computed WITHOUT the previous raw coordinates (which we never store).
     *
     * <p>We only know the previous point was {@code previousDistanceM} from a reference office. By the
     * triangle inequality, the distance between the previous and the current point is at least
     * {@code |currentDistanceToThatOfficeM - previousDistanceM|}. If even that lower bound implies a speed
     * above {@code maxSpeedKmh}, the movement is physically implausible.
     */
    public static boolean isImpossibleTravel(double currentDistanceToPreviousOfficeM, int previousDistanceM,
                                             Duration elapsed, double maxSpeedKmh) {
        double lowerBoundMeters = Math.abs(currentDistanceToPreviousOfficeM - previousDistanceM);
        if (lowerBoundMeters < TRAVEL_NOISE_FLOOR_M) {
            return false;
        }
        double seconds = Math.max(1, elapsed.toMillis() / 1000.0);
        double speedKmh = lowerBoundMeters / seconds * 3.6;
        return speedKmh > maxSpeedKmh;
    }
}
