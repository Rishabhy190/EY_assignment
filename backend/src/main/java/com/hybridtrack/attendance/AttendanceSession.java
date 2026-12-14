package com.hybridtrack.attendance;

import com.hybridtrack.attendance.domain.DailyStatusCalculator.SessionFacts;
import com.hybridtrack.attendance.domain.ReviewStatus;
import com.hybridtrack.attendance.domain.WorkMode;
import com.hybridtrack.common.persistence.BaseEntity;
import com.hybridtrack.integrity.domain.TrustLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One continuous stint of office (WFO) or remote (WFH) work. Heartbeats only move
 * {@code lastVerifiedAt}, so a busy day is a handful of rows, not thousands.
 */
@Entity
@Table(name = "attendance_session")
public class AttendanceSession extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WorkMode mode;

    @Column(name = "office_id")
    private UUID officeId;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "last_verified_at", nullable = false)
    private Instant lastVerifiedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "trust_level")
    private TrustLevel trustLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false)
    private ReviewStatus reviewStatus;

    /** Optimistic locking: concurrent heartbeats on the same session cannot silently overwrite each other. */
    @Version
    private long version;

    protected AttendanceSession() {
    }

    public AttendanceSession(UUID userId, LocalDate workDate, WorkMode mode, UUID officeId, Instant startedAt,
                             TrustLevel trustLevel, ReviewStatus reviewStatus) {
        this.userId = userId;
        this.workDate = workDate;
        this.mode = mode;
        this.officeId = officeId;
        this.startedAt = startedAt;
        this.lastVerifiedAt = startedAt;
        this.trustLevel = trustLevel;
        this.reviewStatus = reviewStatus;
    }

    public void heartbeat(Instant at) {
        if (at.isAfter(lastVerifiedAt)) {
            lastVerifiedAt = at;
        }
    }

    public void close(Instant at) {
        if (endedAt == null) {
            heartbeat(at);
            endedAt = at;
        }
    }

    /** Closes at the last verified ping: hours never extend past verified presence. */
    public void closeAtLastVerified() {
        if (endedAt == null) {
            endedAt = lastVerifiedAt;
        }
    }

    public void approveReview() {
        reviewStatus = ReviewStatus.APPROVED;
    }

    public void rejectReview() {
        reviewStatus = ReviewStatus.REJECTED;
        closeAtLastVerified();
    }

    public boolean isOpen() {
        return endedAt == null;
    }

    public SessionFacts toFacts() {
        return new SessionFacts(mode, reviewStatus, startedAt, lastVerifiedAt, endedAt, officeId);
    }

    public UUID getUserId() {
        return userId;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public WorkMode getMode() {
        return mode;
    }

    public UUID getOfficeId() {
        return officeId;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getLastVerifiedAt() {
        return lastVerifiedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public TrustLevel getTrustLevel() {
        return trustLevel;
    }

    public ReviewStatus getReviewStatus() {
        return reviewStatus;
    }
}
