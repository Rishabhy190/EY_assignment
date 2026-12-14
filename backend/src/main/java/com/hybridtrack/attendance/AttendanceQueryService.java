package com.hybridtrack.attendance;

import com.hybridtrack.attendance.domain.DailyStatusCalculator;
import com.hybridtrack.attendance.domain.DailyStatusCalculator.DailyResult;
import com.hybridtrack.attendance.domain.EventType;
import com.hybridtrack.attendance.domain.ReviewStatus;
import com.hybridtrack.attendance.domain.WorkMode;
import com.hybridtrack.common.security.CurrentUser;
import com.hybridtrack.integrity.domain.TrustLevel;
import com.hybridtrack.office.Office;
import com.hybridtrack.office.OfficeService;
import com.hybridtrack.office.domain.NetworkType;
import com.hybridtrack.org.OrgService;
import com.hybridtrack.org.User;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read side for the employee's own attendance: today's live status and their recorded events. */
@Service
@Transactional(readOnly = true)
public class AttendanceQueryService {

    public record SessionView(UUID id, WorkMode mode, String officeName, Instant startedAt, Instant lastVerifiedAt,
                              Instant endedAt, TrustLevel trustLevel, ReviewStatus reviewStatus) {
    }

    public record TodayView(LocalDate date, String status, Instant firstCheckIn, Integer workedMinutes, boolean late,
                            String homeOfficeName, String timezone, LocalTime workStart, int graceMinutes,
                            SessionView openSession, List<SessionView> sessions) {
    }

    /** What we store about each ping: note there are no coordinates. */
    public record EventView(Instant occurredAt, EventType type, String officeName, Integer distanceM,
                            NetworkType network, TrustLevel trustLevel, List<String> riskSignals, String detail) {
    }

    private final AttendanceSessionRepository sessions;
    private final AttendanceEventRepository events;
    private final OrgService orgService;
    private final OfficeService officeService;
    private final Clock clock;

    public AttendanceQueryService(AttendanceSessionRepository sessions, AttendanceEventRepository events,
                                  OrgService orgService, OfficeService officeService, Clock clock) {
        this.sessions = sessions;
        this.events = events;
        this.orgService = orgService;
        this.officeService = officeService;
        this.clock = clock;
    }

    public TodayView today(CurrentUser current) {
        User user = orgService.getUser(current.id());
        Office home = officeService.getOffice(user.getHomeOfficeId());
        LocalDate today = LocalDate.now(clock.withZone(home.zoneId()));
        Map<UUID, String> officeNames = officeNames();

        List<AttendanceSession> todays = sessions.findByUserIdAndWorkDateOrderByStartedAt(user.getId(), today);
        List<SessionView> views = todays.stream().map(s -> toView(s, officeNames)).toList();
        SessionView open = views.stream().filter(v -> v.endedAt() == null).reduce((a, b) -> b).orElse(null);

        // Computed live from sessions so "worked minutes" is current, not as of the last write.
        String status = "NOT_STARTED";
        DailyResult result = null;
        if (!todays.isEmpty()) {
            result = DailyStatusCalculator.calculate(todays.stream().map(AttendanceSession::toFacts).toList(),
                    home.zoneId(), home.getWorkStart(), home.getGraceMinutes());
            status = result.status().name();
        }
        return new TodayView(today, status,
                result == null ? null : result.firstCheckIn(),
                result == null ? null : result.workedMinutes(),
                result != null && result.late(),
                home.getName(), home.getTimezone(), home.getWorkStart(), home.getGraceMinutes(), open, views);
    }

    public List<EventView> recentEvents(CurrentUser current) {
        Map<UUID, String> officeNames = officeNames();
        Instant since = clock.instant().minus(30, ChronoUnit.DAYS);
        return events.findTop20ByUserIdAndOccurredAtAfterOrderByOccurredAtDesc(current.id(), since).stream()
                .map(e -> new EventView(e.getOccurredAt(), e.getType(),
                        e.getOfficeId() == null ? null : officeNames.get(e.getOfficeId()), e.getDistanceM(),
                        e.getNetwork(), e.getTrustLevel(), e.getRiskSignals(), e.getDetail()))
                .toList();
    }

    private Map<UUID, String> officeNames() {
        return officeService.allOffices().stream().collect(Collectors.toMap(Office::getId, Office::getName));
    }

    private static SessionView toView(AttendanceSession s, Map<UUID, String> officeNames) {
        return new SessionView(s.getId(), s.getMode(), s.getOfficeId() == null ? null : officeNames.get(s.getOfficeId()),
                s.getStartedAt(), s.getLastVerifiedAt(), s.getEndedAt(), s.getTrustLevel(), s.getReviewStatus());
    }
}
