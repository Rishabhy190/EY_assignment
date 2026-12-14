package com.hybridtrack.integrity;

import com.hybridtrack.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A LOW-trust presence claim waiting for (or decided by) the line manager. */
@Entity
@Table(name = "integrity_alert")
public class IntegrityAlert extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "team_id")
    private UUID teamId;

    @Column(name = "session_id")
    private UUID sessionId;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<String> signals;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<String> reasons;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AlertStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "resolved_by")
    private UUID resolvedBy;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "resolution_note")
    private String resolutionNote;

    protected IntegrityAlert() {
    }

    public IntegrityAlert(UUID userId, UUID teamId, UUID sessionId, UUID eventId, List<String> signals,
                          List<String> reasons, Instant createdAt) {
        this.userId = userId;
        this.teamId = teamId;
        this.sessionId = sessionId;
        this.eventId = eventId;
        this.signals = signals;
        this.reasons = reasons;
        this.status = AlertStatus.OPEN;
        this.createdAt = createdAt;
    }

    public void resolve(boolean approved, UUID reviewerId, String note, Instant at) {
        this.status = approved ? AlertStatus.APPROVED : AlertStatus.REJECTED;
        this.resolvedBy = reviewerId;
        this.resolutionNote = note;
        this.resolvedAt = at;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getTeamId() {
        return teamId;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public List<String> getSignals() {
        return signals;
    }

    public List<String> getReasons() {
        return reasons;
    }

    public AlertStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public UUID getResolvedBy() {
        return resolvedBy;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public String getResolutionNote() {
        return resolutionNote;
    }
}
