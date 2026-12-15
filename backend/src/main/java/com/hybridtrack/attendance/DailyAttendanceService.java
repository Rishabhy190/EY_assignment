package com.hybridtrack.attendance;

import com.hybridtrack.attendance.domain.DailyStatusCalculator;
import com.hybridtrack.attendance.domain.DailyStatusCalculator.DailyResult;
import com.hybridtrack.attendance.domain.DailyStatusCalculator.SessionFacts;
import com.hybridtrack.integrity.IntegrityAlertResolvedEvent;
import com.hybridtrack.office.Office;
import com.hybridtrack.office.OfficeService;
import com.hybridtrack.org.OrgService;
import com.hybridtrack.org.User;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Owns the {@code daily_attendance} read model: recomputes a user's day from their sessions
 * after pings, manager reviews and end-of-day session closing.
 * Two bulk paths skip it: {@code EndOfDayJob} inserts ABSENT rows for days with no sessions,
 * and the demo seeder uses {@code DailyStatusCalculator} directly.
 */
@Service
public class DailyAttendanceService {

    private final AttendanceSessionRepository sessions;
    private final DailyAttendanceRepository daily;
    private final OrgService orgService;
    private final OfficeService officeService;
    private final Clock clock;

    public DailyAttendanceService(AttendanceSessionRepository sessions, DailyAttendanceRepository daily,
                                  OrgService orgService, OfficeService officeService, Clock clock) {
        this.sessions = sessions;
        this.daily = daily;
        this.orgService = orgService;
        this.officeService = officeService;
        this.clock = clock;
    }

    @Transactional
    public DailyAttendance recompute(UUID userId, LocalDate date) {
        User user = orgService.getUser(userId);
        return recompute(userId, date, officeService.getOffice(user.getHomeOfficeId()));
    }

    /**
     * Recomputes and upserts the day. Returns null when there is nothing to record yet (no sessions
     * and no existing row): ABSENT is only written by the end-of-day job, once the day is over.
     */
    @Transactional
    public DailyAttendance recompute(UUID userId, LocalDate date, Office homeOffice) {
        List<SessionFacts> facts = sessions.findByUserIdAndWorkDateOrderByStartedAt(userId, date).stream()
                .map(AttendanceSession::toFacts)
                .toList();
        DailyAttendance row = daily.findById(new DailyAttendance.Key(userId, date)).orElse(null);
        if (facts.isEmpty() && row == null) {
            return null;
        }
        DailyResult result = DailyStatusCalculator.calculate(facts, homeOffice.zoneId(), homeOffice.getWorkStart(),
                homeOffice.getGraceMinutes());
        if (row == null) {
            row = new DailyAttendance(userId, date);
        }
        row.apply(result, clock.instant());
        return daily.save(row);
    }

    /** A manager decided a flagged check-in: credit or discard the session, then rebuild that day. */
    @EventListener
    @Transactional
    public void onAlertResolved(IntegrityAlertResolvedEvent event) {
        sessions.findById(event.sessionId()).ifPresent(session -> {
            if (event.approved()) {
                session.approveReview();
            } else {
                session.rejectReview();
            }
            recompute(session.getUserId(), session.getWorkDate());
        });
    }
}
