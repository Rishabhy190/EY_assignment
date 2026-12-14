package com.hybridtrack.office.domain;

/**
 * Pure geofence maths: no Spring, no database, fully unit-tested.
 */
public final class GeoFence {

    private static final double EARTH_RADIUS_M = 6_371_000d;

    private GeoFence() {
    }

    /** Great-circle distance in metres using the haversine formula (accurate to ~0.5% — plenty for geofencing). */
    public static double distanceMeters(GeoPoint a, GeoPoint b) {
        double lat1 = Math.toRadians(a.latitude());
        double lat2 = Math.toRadians(b.latitude());
        double dLat = lat2 - lat1;
        double dLng = Math.toRadians(b.longitude() - a.longitude());
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_M * Math.asin(Math.min(1, Math.sqrt(h)));
    }

    /**
     * Classifies a distance against a circular fence with hysteresis:
     * {@code d <= R} INSIDE, {@code R < d <= R + B} BOUNDARY, {@code d > R + B} OUTSIDE.
     */
    public static Zone classify(double distanceMeters, int radiusMeters, int exitBufferMeters) {
        if (distanceMeters <= radiusMeters) {
            return Zone.INSIDE;
        }
        if (distanceMeters <= radiusMeters + exitBufferMeters) {
            return Zone.BOUNDARY;
        }
        return Zone.OUTSIDE;
    }
}
