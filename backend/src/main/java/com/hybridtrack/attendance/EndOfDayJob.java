package com.hybridtrack.attendance;

import com.hybridtrack.common.config.PolicyProperties;
import com.hybridtrack.office.Office;
import com.hybridtrack.office.OfficeService;
import com.hybridtrack.org.OrgService;
import com.hybridtrack.org.User;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Finalises attendance once an office's local day is over:
 * <ol>
 *   <li>sessions still open are closed at their last verified ping (never later);</li>
 *   <li>on working days, everyone with no activity is marked ABSENT (one set-based INSERT).</li>
 * </ol>
 * Runs hourly so every time zone is handled soon after its midnight. It is idempotent, so running it
 * again (or on several instances at once) gives the same result. When scaling out, add ShedLock to
 * avoid duplicate work (see DESIGN.md §15.3).
 */
@Component
public class EndOfDayJob {

    private static final Logger log = LoggerFactory.getLogger(EndOfDayJob.class);

    private final OfficeService officeService;
    private final OrgService orgService;
    private final AttendanceSessionRepository sessions;
    private final DailyAttendanceRepository daily;
    private final DailyAttendanceService dailyService;
    private final PingNonceRepository nonces;
    private final PolicyProperties policy;
    private final JobProperties jobs;
    private final TransactionTemplate transactions;
    private final Clock clock;

    public EndOfDayJob(OfficeService officeService, OrgService orgService, AttendanceSessionRepository sessions,
                       DailyAttendanceRepository daily, DailyAttendanceService dailyService, PingNonceRepository nonces,
                       PolicyProperties policy, JobProperties jobs, TransactionTemplate transactions, Clock clock) {
        this.officeService = officeService;
        this.orgService = orgService;
        this.sessions = sessions;
        this.daily = daily;
        this.dailyService = dailyService;
        this.nonces = nonces;
        this.policy = policy;
        this.jobs = jobs;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Scheduled(cron = "${hybridtrack.jobs.end-of-day-cron}")
    public void run() {
        int expired = nonces.deleteExpired(clock.instant());
        for (Office office : officeService.allOffices()) {
            LocalDate today = LocalDate.now(clock.withZone(office.zoneId()));
            for (int daysBack = jobs.catchUpDays(); daysBack >= 1; daysBack--) {
                LocalDate date = today.minusDays(daysBack);
                Integer absentees = transactions.execute(status -> finalizeDay(office, date));
                log.info("End of day {} at {}: {} marked absent", date, office.getName(), absentees);
            }
        }
        log.debug("Removed {} expired ping nonces", expired);
    }

    /** Finalises one office's day. Returns the number of users newly marked ABSENT. */
    public int finalizeDay(Office office, LocalDate date) {
        List<UUID> userIds = orgService.usersWithHomeOffice(office.getId()).stream().map(User::getId).toList();
        if (userIds.isEmpty()) {
            return 0;
        }
        sessions.findByUserIdInAndEndedAtIsNullAndWorkDateLessThanEqual(userIds, date).forEach(session -> {
            session.closeAtLastVerified();
            dailyService.recompute(session.getUserId(), session.getWorkDate(), office);
        });
        if (!policy.isWorkingDay(date)) {
            return 0;
        }
        Instant dayEnd = date.plusDays(1).atStartOfDay(office.zoneId()).toInstant();
        return daily.insertAbsentees(office.getId(), date, dayEnd, clock.instant());
    }
}
