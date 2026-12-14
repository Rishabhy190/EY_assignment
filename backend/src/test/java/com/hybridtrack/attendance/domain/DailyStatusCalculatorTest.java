package com.hybridtrack.attendance.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hybridtrack.attendance.domain.DailyStatusCalculator.DailyResult;
import com.hybridtrack.attendance.domain.DailyStatusCalculator.SessionFacts;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DailyStatusCalculatorTest {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final LocalTime START = LocalTime.of(9, 30);
    private static final int GRACE = 15;
    private static final UUID OFFICE = UUID.randomUUID();

    /** Builds an instant from an IST wall-clock time on 15 Dec 2026. */
    private static Instant ist(String time) {
        return LocalTime.parse(time).atDate(java.time.LocalDate.of(2026, 12, 15)).atZone(IST).toInstant();
    }

    private static SessionFacts wfo(ReviewStatus review, String start, String lastVerified, String end) {
        return new SessionFacts(WorkMode.WFO, review, ist(start), ist(lastVerified), end == null ? null : ist(end), OFFICE);
    }

    private static SessionFacts wfh(String start, String end) {
        return new SessionFacts(WorkMode.WFH, ReviewStatus.NOT_REQUIRED, ist(start), ist(start), end == null ? null : ist(end), null);
    }

    private static DailyResult calc(SessionFacts... sessions) {
        return DailyStatusCalculator.calculate(List.of(sessions), IST, START, GRACE);
    }

    @Test
    void noSessionsMeansAbsent() {
        assertThat(calc().status()).isEqualTo(DailyStatus.ABSENT);
    }

    @Test
    void creditedOfficeSessionMeansWfo() {
        DailyResult r = calc(wfo(ReviewStatus.NOT_REQUIRED, "09:20", "18:00", "18:00"));
        assertThat(r.status()).isEqualTo(DailyStatus.WFO);
        assertThat(r.officeId()).isEqualTo(OFFICE);
        assertThat(r.workedMinutes()).isEqualTo(520);
        assertThat(r.late()).isFalse();
    }

    @Test
    void officeBeatsWfhOnTheSameDay() {
        DailyResult r = calc(wfh("08:30", "11:00"), wfo(ReviewStatus.NOT_REQUIRED, "11:45", "17:00", "17:00"));
        assertThat(r.status()).isEqualTo(DailyStatus.WFO);
        assertThat(r.workedMinutes()).isEqualTo(150 + 315);
    }

    @Test
    void onlyPendingOfficeSessionsMeansPendingReview() {
        assertThat(calc(wfo(ReviewStatus.PENDING, "09:00", "17:00", null)).status())
                .isEqualTo(DailyStatus.PENDING_REVIEW);
    }

    @Test
    void approvedReviewCountsAsWfo() {
        assertThat(calc(wfo(ReviewStatus.APPROVED, "09:00", "17:00", "17:00")).status()).isEqualTo(DailyStatus.WFO);
    }

    @Test
    void rejectedSessionsAreIgnored() {
        assertThat(calc(wfo(ReviewStatus.REJECTED, "09:00", "17:00", "17:00")).status()).isEqualTo(DailyStatus.ABSENT);
        assertThat(calc(wfo(ReviewStatus.REJECTED, "09:00", "17:00", "17:00"), wfh("09:00", "17:00")).status())
                .isEqualTo(DailyStatus.WFH);
    }

    @Test
    void lateIsMeasuredInOfficeLocalTimeAfterGrace() {
        assertThat(calc(wfo(ReviewStatus.NOT_REQUIRED, "09:45", "17:00", "17:00")).late()).isFalse(); // exactly at grace
        assertThat(calc(wfo(ReviewStatus.NOT_REQUIRED, "09:46", "17:00", "17:00")).late()).isTrue();
        assertThat(calc(wfh("10:30", "18:00")).late()).isTrue(); // WFH starts count too
    }

    @Test
    void hoursStopAtLastVerifiedPingWhenSessionWasNeverClosed() {
        // checked in 09:30, app never reopened after 10:00: verified presence is 30 minutes
        DailyResult r = calc(wfo(ReviewStatus.NOT_REQUIRED, "09:30", "10:00", null));
        assertThat(r.status()).isEqualTo(DailyStatus.WFO);   // the day still counts as an office day
        assertThat(r.workedMinutes()).isEqualTo(30);         // but hours are verified presence only
        assertThat(r.lastCheckOut()).isNull();
    }
}
