package com.hybridtrack.office;

import com.hybridtrack.common.persistence.BaseEntity;
import com.hybridtrack.office.domain.GeoPoint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalTime;
import java.time.ZoneId;

/** An office location with its circular geofence and attendance policy settings. */
@Entity
@Table(name = "office")
public class Office extends BaseEntity {

    @Column(nullable = false, unique = true)
    private String name;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    @Column(name = "radius_m", nullable = false)
    private int radiusM;

    @Column(nullable = false)
    private String timezone;

    @Column(name = "work_start", nullable = false)
    private LocalTime workStart;

    @Column(name = "grace_minutes", nullable = false)
    private int graceMinutes;

    @Column(nullable = false)
    private int capacity;

    /** If true, a WFO check-in must come from the office network to be auto-credited (see DESIGN.md §10.4). */
    @Column(name = "network_required", nullable = false)
    private boolean networkRequired;

    protected Office() {
    }

    public GeoPoint center() {
        return new GeoPoint(latitude, longitude);
    }

    public ZoneId zoneId() {
        return ZoneId.of(timezone);
    }

    public String getName() {
        return name;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public int getRadiusM() {
        return radiusM;
    }

    public String getTimezone() {
        return timezone;
    }

    public LocalTime getWorkStart() {
        return workStart;
    }

    public int getGraceMinutes() {
        return graceMinutes;
    }

    public int getCapacity() {
        return capacity;
    }

    public boolean isNetworkRequired() {
        return networkRequired;
    }
}
