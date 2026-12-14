package com.hybridtrack.attendance;

import com.hybridtrack.attendance.domain.EventType;
import com.hybridtrack.common.persistence.BaseEntity;
import com.hybridtrack.integrity.domain.TrustLevel;
import com.hybridtrack.office.domain.NetworkType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Append-only audit trail of attendance state changes and refused pings. {@link Immutable}: Hibernate
 * never issues UPDATEs for it. Stores the OUTCOME of location evaluation (office, distance, accuracy),
 * never raw coordinates.
 */
@Entity
@Immutable
@Table(name = "attendance_event")
public class AttendanceEvent extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "device_id")
    private UUID deviceId;

    @Column(name = "session_id")
    private UUID sessionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EventType type;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "office_id")
    private UUID officeId;

    @Enumerated(EnumType.STRING)
    private NetworkType network;

    @Column(name = "distance_m")
    private Integer distanceM;

    @Column(name = "accuracy_m")
    private Integer accuracyM;

    @Enumerated(EnumType.STRING)
    @Column(name = "trust_level")
    private TrustLevel trustLevel;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "risk_signals", nullable = false, columnDefinition = "jsonb")
    private List<String> riskSignals = new ArrayList<>();

    private String detail;

    protected AttendanceEvent() {
    }

    public AttendanceEvent(UUID userId, EventType type, Instant occurredAt) {
        this.userId = userId;
        this.type = type;
        this.occurredAt = occurredAt;
    }

    public AttendanceEvent device(UUID deviceId) {
        this.deviceId = deviceId;
        return this;
    }

    public AttendanceEvent session(UUID sessionId) {
        this.sessionId = sessionId;
        return this;
    }

    public AttendanceEvent office(UUID officeId, Integer distanceM) {
        this.officeId = officeId;
        this.distanceM = distanceM;
        return this;
    }

    public AttendanceEvent network(NetworkType network) {
        this.network = network;
        return this;
    }

    public AttendanceEvent accuracy(Double accuracyM) {
        this.accuracyM = accuracyM == null ? null : (int) Math.round(accuracyM);
        return this;
    }

    public AttendanceEvent trust(TrustLevel trustLevel, List<String> riskSignals) {
        this.trustLevel = trustLevel;
        this.riskSignals = riskSignals;
        return this;
    }

    public AttendanceEvent detail(String detail) {
        this.detail = detail;
        return this;
    }

    public UUID getUserId() {
        return userId;
    }

    public EventType getType() {
        return type;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public UUID getOfficeId() {
        return officeId;
    }

    public NetworkType getNetwork() {
        return network;
    }

    public Integer getDistanceM() {
        return distanceM;
    }

    public TrustLevel getTrustLevel() {
        return trustLevel;
    }

    public List<String> getRiskSignals() {
        return riskSignals;
    }

    public String getDetail() {
        return detail;
    }
}
