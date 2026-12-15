package com.hybridtrack.integrity;

import com.hybridtrack.common.audit.AuditService;
import com.hybridtrack.common.error.ApiException;
import com.hybridtrack.common.security.CurrentUser;
import com.hybridtrack.integrity.domain.RiskSignal;
import com.hybridtrack.org.AccessPolicy;
import com.hybridtrack.org.OrgService;
import com.hybridtrack.org.User;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The manager review queue for LOW-trust presence claims ("score and flag, don't silently block"). */
@Service
public class IntegrityService {

    public record AlertView(UUID id, UUID userId, String userName, Instant createdAt, List<String> signals,
                            List<String> reasons, AlertStatus status, String resolvedByName, Instant resolvedAt,
                            String resolutionNote) {
    }

    public record AlertCounts(long raised, long rejected) {
        public static final AlertCounts NONE = new AlertCounts(0, 0);
    }

    private final IntegrityAlertRepository alerts;
    private final OrgService orgService;
    private final AccessPolicy accessPolicy;
    private final AuditService audit;
    private final ApplicationEventPublisher events;
    private final MeterRegistry meters;
    private final Clock clock;

    public IntegrityService(IntegrityAlertRepository alerts, OrgService orgService, AccessPolicy accessPolicy,
                            AuditService audit, ApplicationEventPublisher events, MeterRegistry meters, Clock clock) {
        this.alerts = alerts;
        this.orgService = orgService;
        this.accessPolicy = accessPolicy;
        this.audit = audit;
        this.events = events;
        this.meters = meters;
        this.clock = clock;
    }

    @Transactional
    public IntegrityAlert raise(User user, UUID sessionId, UUID eventId, Set<RiskSignal> signals, List<String> reasons) {
        List<String> signalNames = signals.stream().map(Enum::name).sorted().toList();
        signalNames.forEach(signal -> meters.counter("hybridtrack.integrity.alerts.raised", "signal", signal).increment());
        // Managers and leadership have no team in this model, so their own flagged check-ins
        // (and new devices) have no reviewer in v1. Documented limitation: production would route
        // them to the next level up.
        return alerts.save(new IntegrityAlert(user.getId(), user.getTeamId(), sessionId, eventId, signalNames,
                reasons, clock.instant()));
    }

    @Transactional(readOnly = true)
    public List<AlertView> listForTeam(CurrentUser viewer, UUID teamId, AlertStatus status) {
        accessPolicy.assertCanManageTeam(viewer, teamId);
        List<IntegrityAlert> found = status == null
                ? alerts.findTop50ByTeamIdOrderByCreatedAtDesc(teamId)
                : alerts.findByTeamIdAndStatusOrderByCreatedAtDesc(teamId, status);
        Set<UUID> userIds = new HashSet<>();
        found.forEach(a -> {
            userIds.add(a.getUserId());
            if (a.getResolvedBy() != null) {
                userIds.add(a.getResolvedBy());
            }
        });
        Map<UUID, User> users = orgService.usersById(userIds);
        return found.stream().map(a -> toView(a, users)).toList();
    }

    /** Approve credits the office session; reject discards it. Both are audited and need a note. */
    @Transactional
    public AlertView resolve(CurrentUser viewer, UUID alertId, boolean approve, String note) {
        IntegrityAlert alert = alerts.findById(alertId).orElseThrow(() -> ApiException.notFound("Alert"));
        accessPolicy.assertCanManageUser(viewer, alert.getUserId());
        if (alert.getStatus() != AlertStatus.OPEN) {
            throw ApiException.conflict("ALERT_ALREADY_RESOLVED", "This alert has already been resolved");
        }
        alert.resolve(approve, viewer.id(), note, clock.instant());
        audit.record(viewer.id(), approve ? "ALERT_APPROVED" : "ALERT_REJECTED", "INTEGRITY_ALERT", alertId, note);
        if (alert.getSessionId() != null) {
            events.publishEvent(new IntegrityAlertResolvedEvent(alertId, alert.getSessionId(), approve));
        }
        return toView(alert, orgService.usersById(Set.of(alert.getUserId(), viewer.id())));
    }

    @Transactional(readOnly = true)
    public Map<UUID, AlertCounts> countsByUser(Collection<UUID> userIds, Instant since) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return alerts.countsByUser(userIds, since).stream()
                .collect(Collectors.toMap(IntegrityAlertRepository.UserAlertCounts::getUserId,
                        c -> new AlertCounts(c.getRaised(), c.getRejected())));
    }

    @Transactional(readOnly = true)
    public long openAlertCount() {
        return alerts.countByStatus(AlertStatus.OPEN);
    }

    @Transactional(readOnly = true)
    public long openAlertCountForTeam(UUID teamId) {
        return alerts.countByTeamIdAndStatus(teamId, AlertStatus.OPEN);
    }

    private static AlertView toView(IntegrityAlert a, Map<UUID, User> users) {
        User subject = users.get(a.getUserId());
        User reviewer = a.getResolvedBy() == null ? null : users.get(a.getResolvedBy());
        return new AlertView(a.getId(), a.getUserId(), subject == null ? null : subject.getFullName(), a.getCreatedAt(),
                a.getSignals(), a.getReasons(), a.getStatus(), reviewer == null ? null : reviewer.getFullName(),
                a.getResolvedAt(), a.getResolutionNote());
    }
}
