package com.hybridtrack.office.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GeoFenceTest {

    private static final GeoPoint BENGALURU = new GeoPoint(12.9352, 77.6245);
    private static final GeoPoint MUMBAI = new GeoPoint(19.0596, 72.8656);

    @Test
    void distanceToSamePointIsZero() {
        assertThat(GeoFence.distanceMeters(BENGALURU, BENGALURU)).isZero();
    }

    @Test
    void distanceBetweenCitiesMatchesKnownValue() {
        // Bengaluru (Koramangala) -> Mumbai (BKC) is roughly 845 km as the crow flies
        assertThat(GeoFence.distanceMeters(BENGALURU, MUMBAI)).isCloseTo(845_000, within(10_000d));
    }

    @Test
    void smallOffsetsAreMeasuredInMetres() {
        // 0.001 degrees of latitude is ~111 m everywhere on Earth
        GeoPoint north = new GeoPoint(BENGALURU.latitude() + 0.001, BENGALURU.longitude());
        assertThat(GeoFence.distanceMeters(BENGALURU, north)).isCloseTo(111.2, within(0.5));
    }

    @ParameterizedTest(name = "{0} m with R=150, B=50 -> {1}")
    @CsvSource({
            "0,      INSIDE",
            "150,    INSIDE",
            "150.1,  BOUNDARY",
            "200,    BOUNDARY",
            "200.1,  OUTSIDE",
            "5000,   OUTSIDE"
    })
    void classifiesWithHysteresisBand(double distance, Zone expected) {
        assertThat(GeoFence.classify(distance, 150, 50)).isEqualTo(expected);
    }

    @Test
    void rejectsOutOfRangeCoordinates() {
        assertThatThrownBy(() -> new GeoPoint(91, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GeoPoint(0, 181)).isInstanceOf(IllegalArgumentException.class);
    }
}
