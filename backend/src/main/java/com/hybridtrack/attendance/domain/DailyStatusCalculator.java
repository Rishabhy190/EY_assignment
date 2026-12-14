package com.hybridtrack.attendance.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Derives one day's attendance from that day's sessions. Pure and deterministic, so the
 * daily read model can be rebuilt at any time (e.g. after changing the grace period).
 *
 * <p>Precedence (first match wins): WFO (a credited office session) > PENDING_REVIEW (office
 * sessions all awaiting review) > WFH > ABSENT. Rejected sessions are ignored entirely.
 */
public final class DailyStatusCalculator {

    /** The facts about a session that the calculation needs (decoupled from the JPA entity). */
    public record SessionFacts(WorkMode mode, ReviewStatus review, Instant startedAt, Instant lastVerifiedAt,
                               Instant endedAt, UUID officeId) {

        /** Hours count verified presence only: an open session ends at its last verified ping. */
        Instant effectiveEnd() {
            return endedAt != null ? endedAt : lastVerifiedAt;
        }
    }

    public record DailyResult(DailyStatus status, Instant firstCheckIn, Instant lastCheckOut, Integer workedMinutes,
                              boolean late, UUID officeId) {

        public static final DailyResult ABSENT = new DailyResult(DailyStatus.ABSENT, null, null, null, false, null);
    }

    private DailyStatusCalculator() {
    }

    public static DailyResult calculate(List<SessionFacts> sessions, ZoneId zone, LocalTime workStart, int graceMinutes) {
        List<SessionFacts> relevant = sessions.stream()
                .filter(s -> s.review() != ReviewStatus.REJECTED)
                .sorted(Comparator.comparing(SessionFacts::startedAt))
                .toList();
        if (relevant.isEmpty()) {
            return DailyResult.ABSENT;
        }

        List<SessionFacts> creditedOffice = relevant.stream()
                .filter(s -> s.mode() == WorkMode.WFO && s.review().isCredited()).toList();
        List<SessionFacts> pendingOffice = relevant.stream()
                .filter(s -> s.mode() == WorkMode.WFO && s.review() == ReviewStatus.PENDING).toList();

        DailyStatus status;
        UUID officeId = null;
        if (!creditedOffice.isEmpty()) {
            status = DailyStatus.WFO;
            officeId = creditedOffice.get(0).officeId();
        } else if (!pendingOffice.isEmpty()) {
            status = DailyStatus.PENDING_REVIEW;
            officeId = pendingOffice.get(0).officeId();
        } else {
            status = DailyStatus.WFH;
        }

        Instant firstCheckIn = relevant.get(0).startedAt();
        LocalTime localStart = firstCheckIn.atZone(zone).toLocalTime();
        boolean late = localStart.isAfter(workStart.plusMinutes(graceMinutes));

        Instant lastCheckOut = relevant.stream().map(SessionFacts::endedAt).filter(Objects::nonNull)
                .max(Comparator.naturalOrder()).orElse(null);
        long minutes = relevant.stream()
                .mapToLong(s -> Math.max(0, Duration.between(s.startedAt(), s.effectiveEnd()).toMinutes()))
                .sum();

        return new DailyResult(status, firstCheckIn, lastCheckOut, (int) minutes, late, officeId);
    }
}
