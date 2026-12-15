package com.hybridtrack.attendance;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hybridtrack.attendance.domain.EventType;
import com.hybridtrack.attendance.domain.PingAction;
import com.hybridtrack.attendance.domain.ReviewStatus;
import com.hybridtrack.attendance.domain.WorkMode;
import com.hybridtrack.common.error.ApiException;
import com.hybridtrack.common.security.CurrentUser;
import com.hybridtrack.common.security.RateLimitProperties;
import com.hybridtrack.common.security.RateLimiter;
import com.hybridtrack.device.Device;
import com.hybridtrack.device.DeviceService;
import com.hybridtrack.device.domain.SignatureVerifier;
import com.hybridtrack.integrity.IntegrityProperties;
import com.hybridtrack.integrity.IntegrityService;
import com.hybridtrack.integrity.domain.PlausibilityChecks;
import com.hybridtrack.integrity.domain.ReasonFormatter;
import com.hybridtrack.integrity.domain.RiskSignal;
import com.hybridtrack.integrity.domain.TrustEvaluator;
import com.hybridtrack.integrity.domain.TrustLevel;
import com.hybridtrack.office.GeofenceProperties;
import com.hybridtrack.office.Office;
import com.hybridtrack.office.OfficeService;
import com.hybridtrack.office.OfficeService.LocationAssessment;
import com.hybridtrack.office.OfficeService.NetworkAssessment;
import com.hybridtrack.office.domain.GeoFence;
import com.hybridtrack.office.domain.GeoPoint;
import com.hybridtrack.office.domain.NetworkType;
import com.hybridtrack.office.domain.Zone;
import com.hybridtrack.org.OrgService;
import com.hybridtrack.org.User;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The attendance write path: signed location pings drive automatic check-in, heartbeat and check-out.
 *
 * <p>Pipeline for every ping (DESIGN.md §5.1):
 * <ol>
 *   <li>rate limit, parse and validate the raw body</li>
 *   <li>device must be the caller's ACTIVE device</li>
 *   <li>nonce consumed atomically (single use, 60 s) - defeats replay</li>
 *   <li>ECDSA signature over the exact raw body - defeats scripts and tampering</li>
 *   <li>GPS accuracy must be usable</li>
 *   <li>geofence + network + plausibility signals produce a trust level; the action is applied</li>
 * </ol>
 * Steps 1-5 happen outside the main transaction so a refused ping still leaves an audit event.
 */
@Service
public class AttendanceService {

    public static final String SIGNATURE_HEADER = "X-Device-Signature";

    public record ChallengeResponse(String nonce, Instant expiresAt) {
    }

    /** The signed ping body. The signature covers the exact bytes sent, so nothing can be altered in transit. */
    public record PingRequest(@NotNull PingAction action,
                              @NotBlank @Size(max = 64) String nonce,
                              @NotNull UUID deviceId,
                              @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
                              @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
                              @NotNull @PositiveOrZero Double accuracyM,
                              @NotNull Long clientTimestamp) {
    }

    public enum PingOutcome {
        CHECKED_IN, PENDING_REVIEW, PRESENCE_CONFIRMED, CHECKED_OUT, NOT_AT_OFFICE,
        WFH_STARTED, WFH_ACTIVE, DAY_ENDED, NOTHING_TO_END
    }

    public record PingResult(PingOutcome outcome, String message, TrustLevel trustLevel, Set<RiskSignal> signals,
                             String todayStatus, String officeName, Integer distanceM) {
    }

    /** Everything known about one ping after verification. */
    private record PingContext(User user, Device device, PingRequest request, GeoPoint point,
                               LocationAssessment nearest, NetworkAssessment network, Set<RiskSignal> contextSignals,
                               Instant now, LocalDate today) {
    }

    private record Step(PingOutcome outcome, String message, TrustLevel trust, Set<RiskSignal> signals,
                        String officeName, Integer distanceM) {
        static Step of(PingOutcome outcome, String message) {
            return new Step(outcome, message, null, Set.of(), null, null);
        }
    }

    private static final SecureRandom RANDOM = new SecureRandom();

    private final PingNonceRepository nonces;
    private final AttendanceSessionRepository sessions;
    private final AttendanceEventRepository events;
    private final DailyAttendanceService dailyService;
    private final DeviceService deviceService;
    private final OfficeService officeService;
    private final OrgService orgService;
    private final IntegrityService integrityService;
    private final IntegrityProperties integrity;
    private final GeofenceProperties geofence;
    private final RateLimiter rateLimiter;
    private final RateLimitProperties rateLimits;
    private final ObjectMapper objectMapper;
    private final Validator validator;
    private final TransactionTemplate transactions;
    private final PingMetrics metrics;
    private final Clock clock;

    public AttendanceService(PingNonceRepository nonces, AttendanceSessionRepository sessions,
                             AttendanceEventRepository events, DailyAttendanceService dailyService,
                             DeviceService deviceService, OfficeService officeService, OrgService orgService,
                             IntegrityService integrityService, IntegrityProperties integrity,
                             GeofenceProperties geofence, RateLimiter rateLimiter, RateLimitProperties rateLimits,
                             ObjectMapper objectMapper, Validator validator, TransactionTemplate transactions,
                             PingMetrics metrics, Clock clock) {
        this.nonces = nonces;
        this.sessions = sessions;
        this.events = events;
        this.dailyService = dailyService;
        this.deviceService = deviceService;
        this.officeService = officeService;
        this.orgService = orgService;
        this.integrityService = integrityService;
        this.integrity = integrity;
        this.geofence = geofence;
        this.rateLimiter = rateLimiter;
        this.rateLimits = rateLimits;
        this.objectMapper = objectMapper;
        this.validator = validator;
        this.transactions = transactions;
        this.metrics = metrics;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ challenge

    public ChallengeResponse issueChallenge(CurrentUser user) {
        rateLimiter.consume("challenge:" + user.id(), rateLimits.pingsPerMinute());
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expiresAt = clock.instant().plus(integrity.nonceTtl());
        nonces.save(new PingNonce(nonce, user.id(), expiresAt));
        return new ChallengeResponse(nonce, expiresAt);
    }

    // ------------------------------------------------------------------ ping pipeline

    public PingResult ping(CurrentUser user, String rawBody, String signature, String clientIp) {
        try {
            PingResult result = verifyAndProcess(user, rawBody, signature, clientIp);
            metrics.accepted(result);
            return result;
        } catch (ApiException e) {
            metrics.rejected(e.code());
            throw e;
        }
    }

    private PingResult verifyAndProcess(CurrentUser user, String rawBody, String signature, String clientIp) {
        rateLimiter.consume("ping:" + user.id(), rateLimits.pingsPerMinute());
        PingRequest request = parseAndValidate(rawBody);
        Device device = deviceService.requireActiveDevice(user.id(), request.deviceId());
        Instant now = clock.instant();

        if (nonces.consume(request.nonce(), user.id(), now) == 0) {
            recordRejected(user.id(), device.getId(), now, "INVALID_CHALLENGE");
            throw ApiException.unauthorized("INVALID_CHALLENGE", "Challenge is invalid, expired or already used");
        }
        if (!SignatureVerifier.verify(device.getPublicKey(), rawBody.getBytes(UTF_8), signature)) {
            recordRejected(user.id(), device.getId(), now, "INVALID_SIGNATURE");
            throw ApiException.unauthorized("INVALID_SIGNATURE", "Request signature is invalid");
        }
        if (request.accuracyM() > geofence.maxAccuracyM()) {
            throw ApiException.unprocessable("LOCATION_TOO_IMPRECISE", String.format(Locale.ROOT,
                    "GPS accuracy is %.0f m but at most %d m is needed. Move near a window and try again.",
                    request.accuracyM(), geofence.maxAccuracyM()));
        }
        try {
            return transactions.execute(status -> process(user, device, request, clientIp, now));
        } catch (DataIntegrityViolationException | OptimisticLockingFailureException e) {
            throw ApiException.conflict("CONCURRENT_UPDATE", "Another update was processed at the same time; please retry");
        }
    }

    private PingResult process(CurrentUser current, Device device, PingRequest request, String clientIp, Instant now) {
        User user = orgService.getUser(current.id());
        Office home = officeService.getOffice(user.getHomeOfficeId());
        LocalDate today = LocalDate.ofInstant(now, home.zoneId());
        GeoPoint point = new GeoPoint(request.latitude(), request.longitude());
        LocationAssessment nearest = officeService.assessLocation(point);
        NetworkAssessment network = officeService.classifyNetwork(clientIp);

        Set<RiskSignal> signals = plausibilitySignals(device, request, point, now);
        int repeats = deviceService.recordPing(device.getId(), now, nearest.nearestOffice().getId(),
                nearest.distanceM(), locationHash(device.getId(), request));
        if (repeats >= integrity.staticCoordinateRepeats()) {
            signals.add(RiskSignal.STATIC_COORDINATES);
        }

        closeSessionsFromEarlierDays(user.getId(), today);
        PingContext ctx = new PingContext(user, device, request, point, nearest, network, signals, now, today);
        Step step = switch (request.action()) {
            case PRESENCE -> presence(ctx);
            case START_WFH -> startWfh(ctx);
            case END_DAY -> endDay(ctx);
        };
        DailyAttendance record = dailyService.recompute(user.getId(), today, home);
        return new PingResult(step.outcome(), step.message(), step.trust(), step.signals(),
                record == null ? "NOT_STARTED" : record.getStatus().name(), step.officeName(), step.distanceM());
    }

    /** PRESENCE: heartbeat or check-out an open office session, or evaluate a new check-in. */
    private Step presence(PingContext ctx) {
        Optional<AttendanceSession> openOffice = sessions.findByUserIdAndModeAndEndedAtIsNull(ctx.user().getId(), WorkMode.WFO);
        Optional<AttendanceSession> openWfh = sessions.findByUserIdAndModeAndEndedAtIsNull(ctx.user().getId(), WorkMode.WFH);

        if (openOffice.isPresent()) {
            AttendanceSession session = openOffice.get();
            Office office = officeService.getOffice(session.getOfficeId());
            LocationAssessment relative = officeService.assessAgainst(office, ctx.point());
            if (relative.zone() != Zone.OUTSIDE) {
                session.heartbeat(ctx.now()); // INSIDE or BOUNDARY: hysteresis keeps the session open
                boolean pending = session.getReviewStatus() == ReviewStatus.PENDING;
                return new Step(pending ? PingOutcome.PENDING_REVIEW : PingOutcome.PRESENCE_CONFIRMED,
                        pending ? "Presence recorded at " + office.getName() + "; your check-in is awaiting manager review."
                                : "Presence confirmed at " + office.getName() + ".",
                        session.getTrustLevel(), Set.of(), office.getName(), relative.distanceM());
            }
            session.close(ctx.now());
            saveEvent(ctx, EventType.CHECK_OUT, session, office, relative.distanceM(), null, Set.of(), "left geofence");
            if (ctx.nearest().zone() != Zone.INSIDE) {
                return new Step(PingOutcome.CHECKED_OUT, "You left " + office.getName() + ". Checked out.",
                        null, Set.of(), office.getName(), relative.distanceM());
            }
            // Now inside a different office: fall through and evaluate a check-in there in the same ping,
            // with the same trust rules (a physically impossible jump is flagged, not silently credited).
            // Flush the close first: Hibernate flushes inserts before updates, and uq_session_one_open
            // allows only one open WFO session per user.
            sessions.flush();
        }

        boolean gpsInside = ctx.nearest().zone() == Zone.INSIDE;
        Office candidate = gpsInside || ctx.network().type() != NetworkType.OFFICE_LAN
                ? ctx.nearest().nearestOffice()
                : officeService.getOffice(ctx.network().officeId());
        int distance = officeService.assessAgainst(candidate, ctx.point()).distanceM();
        boolean networkMatches = candidate.getId().equals(ctx.network().officeId());

        TrustEvaluator.Assessment assessment = TrustEvaluator.evaluate(new TrustEvaluator.Input(
                gpsInside, ctx.network().type(), networkMatches, candidate.isNetworkRequired(), ctx.contextSignals()));

        if (!assessment.claimsOfficePresence()) {
            if (openWfh.isPresent()) {
                openWfh.get().heartbeat(ctx.now());
                return Step.of(PingOutcome.WFH_ACTIVE, "Working from home. Nearest office: "
                        + candidate.getName() + " (" + formatDistance(distance) + " away).");
            }
            return new Step(PingOutcome.NOT_AT_OFFICE, "You are " + formatDistance(distance) + " from "
                    + candidate.getName() + ". If you are working remotely, start a WFH day.",
                    null, Set.of(), candidate.getName(), distance);
        }

        // Arriving at the office ends a WFH stint started earlier in the day.
        openWfh.ifPresent(wfh -> {
            wfh.close(ctx.now());
            saveEvent(ctx, EventType.CHECK_OUT, wfh, null, null, null, Set.of(), "WFH ended: arrived at office");
        });

        TrustLevel trust = assessment.trust();
        ReviewStatus review = trust.isCredited() ? ReviewStatus.NOT_REQUIRED : ReviewStatus.PENDING;
        AttendanceSession session = sessions.save(new AttendanceSession(ctx.user().getId(), ctx.today(), WorkMode.WFO,
                candidate.getId(), ctx.now(), trust, review));
        AttendanceEvent event = saveEvent(ctx, EventType.CHECK_IN, session, candidate, distance, trust,
                assessment.signals(), null);

        if (review == ReviewStatus.PENDING) {
            List<String> reasons = ReasonFormatter.explain(assessment.signals(), candidate.getName(), gpsInside, distance);
            integrityService.raise(ctx.user(), session.getId(), event.getId(), assessment.signals(), reasons);
            return new Step(PingOutcome.PENDING_REVIEW, "Check-in at " + candidate.getName()
                    + " recorded but needs manager review: " + String.join("; ", reasons) + ".",
                    trust, assessment.signals(), candidate.getName(), distance);
        }
        return new Step(PingOutcome.CHECKED_IN, "Checked in at " + candidate.getName() + ".",
                trust, assessment.signals(), candidate.getName(), distance);
    }

    /** START_WFH: only allowed away from every office (office check-in is automatic). */
    private Step startWfh(PingContext ctx) {
        if (ctx.nearest().zone() == Zone.INSIDE || ctx.network().type() == NetworkType.OFFICE_LAN) {
            throw ApiException.conflict("AT_OFFICE", "You appear to be at " + ctx.nearest().nearestOffice().getName()
                    + ". Office check-in happens automatically.");
        }
        sessions.findByUserIdAndModeAndEndedAtIsNull(ctx.user().getId(), WorkMode.WFO).ifPresent(office -> {
            office.close(ctx.now());
            saveEvent(ctx, EventType.CHECK_OUT, office, null, null, null, Set.of(), "left office to work from home");
        });
        Optional<AttendanceSession> openWfh = sessions.findByUserIdAndModeAndEndedAtIsNull(ctx.user().getId(), WorkMode.WFH);
        if (openWfh.isPresent()) {
            openWfh.get().heartbeat(ctx.now());
            return Step.of(PingOutcome.WFH_ACTIVE, "You are already working from home today.");
        }
        AttendanceSession session = sessions.save(new AttendanceSession(ctx.user().getId(), ctx.today(), WorkMode.WFH,
                null, ctx.now(), null, ReviewStatus.NOT_REQUIRED));
        // Privacy: for WFH we record only that the device was outside every office, not where it was.
        saveEvent(ctx, EventType.WFH_START, session, null, null, null, Set.of(), null);
        return Step.of(PingOutcome.WFH_STARTED, "Work from home started. Have a productive day!");
    }

    /** END_DAY: close whatever is open. */
    private Step endDay(PingContext ctx) {
        List<AttendanceSession> open = sessions.findByUserIdAndEndedAtIsNull(ctx.user().getId());
        if (open.isEmpty()) {
            return Step.of(PingOutcome.NOTHING_TO_END, "Nothing to end: you have no active session.");
        }
        open.forEach(session -> {
            session.close(ctx.now());
            saveEvent(ctx, EventType.DAY_END, session, null, null, null, Set.of(), session.getMode().name());
        });
        return Step.of(PingOutcome.DAY_ENDED, "Day ended. See you tomorrow!");
    }

    // ------------------------------------------------------------------ helpers

    private Set<RiskSignal> plausibilitySignals(Device device, PingRequest request, GeoPoint point, Instant now) {
        EnumSet<RiskSignal> signals = EnumSet.noneOf(RiskSignal.class);
        if (PlausibilityChecks.isClockSkewed(Instant.ofEpochMilli(request.clientTimestamp()), now,
                integrity.clockSkewTolerance())) {
            signals.add(RiskSignal.CLOCK_SKEW);
        }
        if (PlausibilityChecks.isSuspiciouslyAccurate(request.accuracyM(), integrity.suspiciousAccuracyM())) {
            signals.add(RiskSignal.SUSPICIOUS_ACCURACY);
        }
        if (device.getLastPingAt() != null && device.getLastPingOfficeId() != null && device.getLastPingDistanceM() != null) {
            Office reference = officeService.getOffice(device.getLastPingOfficeId());
            double currentDistance = GeoFence.distanceMeters(point, reference.center());
            if (PlausibilityChecks.isImpossibleTravel(currentDistance, device.getLastPingDistanceM(),
                    Duration.between(device.getLastPingAt(), now), integrity.maxTravelSpeedKmh())) {
                signals.add(RiskSignal.IMPOSSIBLE_TRAVEL);
            }
        }
        return signals;
    }

    /** Sessions left open on a previous day (no END_DAY, app closed) end at their last verified ping. */
    private void closeSessionsFromEarlierDays(UUID userId, LocalDate today) {
        sessions.findByUserIdAndEndedAtIsNull(userId).stream()
                .filter(s -> s.getWorkDate().isBefore(today))
                .forEach(s -> {
                    s.closeAtLastVerified();
                    dailyService.recompute(userId, s.getWorkDate());
                });
    }

    private AttendanceEvent saveEvent(PingContext ctx, EventType type, AttendanceSession session, Office office,
                                      Integer distanceM, TrustLevel trust, Set<RiskSignal> signals, String detail) {
        AttendanceEvent event = new AttendanceEvent(ctx.user().getId(), type, ctx.now())
                .device(ctx.device().getId())
                .session(session == null ? null : session.getId())
                .office(office == null ? null : office.getId(), distanceM)
                .network(ctx.network().type())
                .accuracy(ctx.request().accuracyM())
                .trust(trust, signals.stream().map(Enum::name).sorted().collect(Collectors.toList()))
                .detail(detail);
        return events.save(event);
    }

    private void recordRejected(UUID userId, UUID deviceId, Instant now, String reason) {
        events.save(new AttendanceEvent(userId, EventType.REJECTED_PING, now).device(deviceId).detail(reason));
    }

    private PingRequest parseAndValidate(String rawBody) {
        PingRequest request;
        try {
            request = objectMapper.readValue(rawBody, PingRequest.class);
        } catch (JsonProcessingException | IllegalArgumentException e) {
            throw ApiException.badRequest("MALFORMED_REQUEST", "Ping body is not valid JSON for this endpoint");
        }
        if (request == null) {
            throw ApiException.badRequest("MALFORMED_REQUEST", "Ping body is required");
        }
        Set<ConstraintViolation<PingRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            String detail = violations.stream().map(v -> v.getPropertyPath() + " " + v.getMessage())
                    .sorted().collect(Collectors.joining(", "));
            throw ApiException.badRequest("VALIDATION_FAILED", detail);
        }
        return request;
    }

    /**
     * Detects repeated identical coordinates without storing them: a SHA-256 of the coordinates,
     * salted with the device id, overwritten on every ping.
     */
    private static String locationHash(UUID deviceId, PingRequest request) {
        String material = deviceId + "|" + String.format(Locale.ROOT, "%.7f|%.7f", request.latitude(), request.longitude());
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(material.getBytes(UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String formatDistance(int meters) {
        return meters < 1000 ? meters + " m" : String.format(Locale.ROOT, "%.1f km", meters / 1000.0);
    }
}
