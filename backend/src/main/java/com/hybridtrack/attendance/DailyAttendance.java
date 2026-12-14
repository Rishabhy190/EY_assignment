package com.hybridtrack.attendance;

import com.hybridtrack.attendance.domain.DailyStatus;
import com.hybridtrack.attendance.domain.DailyStatusCalculator.DailyResult;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Read model: one row per user per day, derived from sessions by {@code DailyStatusCalculator}.
 * Dashboards and outlier detection read only this table.
 */
@Entity
@Table(name = "daily_attendance")
public class DailyAttendance {

    @Embeddable
    public static class Key implements Serializable {

        @Column(name = "user_id")
        private UUID userId;

        @Column(name = "work_date")
        private LocalDate workDate;

        protected Key() {
        }

        public Key(UUID userId, LocalDate workDate) {
            this.userId = userId;
            this.workDate = workDate;
        }

        public UUID getUserId() {
            return userId;
        }

        public LocalDate getWorkDate() {
            return workDate;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(userId, k.userId) && Objects.equals(workDate, k.workDate);
        }

        @Override
        public int hashCode() {
            return Objects.hash(userId, workDate);
        }
    }

    @EmbeddedId
    private Key id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DailyStatus status;

    @Column(name = "first_check_in")
    private Instant firstCheckIn;

    @Column(name = "last_check_out")
    private Instant lastCheckOut;

    @Column(name = "worked_minutes")
    private Integer workedMinutes;

    @Column(nullable = false)
    private boolean late;

    @Column(name = "office_id")
    private UUID officeId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DailyAttendance() {
    }

    public DailyAttendance(UUID userId, LocalDate workDate) {
        this.id = new Key(userId, workDate);
    }

    public void apply(DailyResult result, Instant now) {
        this.status = result.status();
        this.firstCheckIn = result.firstCheckIn();
        this.lastCheckOut = result.lastCheckOut();
        this.workedMinutes = result.workedMinutes();
        this.late = result.late();
        this.officeId = result.officeId();
        this.updatedAt = now;
    }

    public UUID getUserId() {
        return id.getUserId();
    }

    public LocalDate getWorkDate() {
        return id.getWorkDate();
    }

    public DailyStatus getStatus() {
        return status;
    }

    public Instant getFirstCheckIn() {
        return firstCheckIn;
    }

    public Instant getLastCheckOut() {
        return lastCheckOut;
    }

    public Integer getWorkedMinutes() {
        return workedMinutes;
    }

    public boolean isLate() {
        return late;
    }

    public UUID getOfficeId() {
        return officeId;
    }
}
