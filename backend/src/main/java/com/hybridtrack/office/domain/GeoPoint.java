package com.hybridtrack.office.domain;

/** A WGS-84 coordinate. Exists only in memory: raw coordinates are never persisted. */
public record GeoPoint(double latitude, double longitude) {

    public GeoPoint {
        if (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180
                || Double.isNaN(latitude) || Double.isNaN(longitude)) {
            throw new IllegalArgumentException("Coordinates out of range");
        }
    }
}
