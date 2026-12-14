package com.hybridtrack.demo;

import com.hybridtrack.attendance.AttendanceEvent;
import com.hybridtrack.attendance.AttendanceEventRepository;
import com.hybridtrack.attendance.AttendanceSession;
import com.hybridtrack.attendance.AttendanceSessionRepository;
import com.hybridtrack.attendance.DailyAttendance;
import com.hybridtrack.attendance.DailyAttendanceRepository;
import com.hybridtrack.attendance.domain.DailyStatusCalculator;
import com.hybridtrack.attendance.domain.EventType;
import com.hybridtrack.attendance.domain.ReviewStatus;
import com.hybridtrack.attendance.domain.WorkMode;
import com.hybridtrack.common.config.PolicyProperties;
import com.hybridtrack.device.Device;
import com.hybridtrack.device.DeviceRepository;
import com.hybridtrack.device.DeviceStatus;
import com.hybridtrack.integrity.IntegrityAlert;
import com.hybridtrack.integrity.IntegrityAlertRepository;
import com.hybridtrack.integrity.domain.ReasonFormatter;
import com.hybridtrack.integrity.domain.RiskSignal;
import com.hybridtrack.integrity.domain.TrustLevel;
import com.hybridtrack.office.Office;
import com.hybridtrack.office.OfficeService;
import com.hybridtrack.office.domain.NetworkType;
import com.hybridtrack.org.Role;
import com.hybridtrack.org.Team;
import com.hybridtrack.org.TeamRepository;
import com.hybridtrack.org.User;
import com.hybridtrack.org.UserRepository;
import java.security.KeyPairGenerator;
import java.security.spec.ECGenParameterSpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Seeds a realistic organisation with 60 days of history so every dashboard has data on first start.
 * Deterministic (fixed random seed), and it plants the patterns the outlier rules and the integrity
 * queue are meant to catch. Runs only in the {@code demo} profile and only on an empty database.
 *
 * <p>As a demo tool it writes through repositories of several features directly.
 */
@Component
@Profile("demo")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    public static final String PASSWORD = "Demo@1234";
    private static final int HISTORY_DAYS = 60;
    private static final String DOMAIN = "@hybridtrack.dev";

    /** Behaviour of one person: probability of office day / absence / lateness, typical office hours. */
    private record Behaviour(double wfo, double absent, double late, double officeHours) {
        Behaviour withWfo(double value) {
            return new Behaviour(value, absent, late, officeHours);
        }
    }

    private enum Trait { NORMAL, CHRONIC_LATE, FREQUENT_ABSENCE, ALWAYS_REMOTE, SHORT_HOURS, INTEGRITY_RISK, VPN_ALERT,
        PENDING_DEVICE, SHARED_DEVICE_OWNER, SHARED_DEVICE_SECOND, DEMO_EMPLOYEE }

    private record MemberSpec(String name, Trait trait) {
    }

    private record TeamSpec(String name, String manager, String office, double baseWfo, List<MemberSpec> members) {
    }

    private static final List<TeamSpec> TEAMS = List.of(
            new TeamSpec("Platform Engineering", "Vikram Mehta", "Bengaluru", 0.74, List.of(
                    new MemberSpec("Rahul Sharma", Trait.DEMO_EMPLOYEE),
                    new MemberSpec("Rohan Verma", Trait.CHRONIC_LATE),
                    new MemberSpec("Kavya Menon", Trait.FREQUENT_ABSENCE),
                    new MemberSpec("Aditya Singh", Trait.ALWAYS_REMOTE),
                    new MemberSpec("Neha Gupta", Trait.SHORT_HOURS),
                    new MemberSpec("Sameer Khan", Trait.INTEGRITY_RISK),
                    new MemberSpec("Ishaan Das", Trait.PENDING_DEVICE),
                    new MemberSpec("Karan Malhotra", Trait.SHARED_DEVICE_OWNER),
                    new MemberSpec("Pooja Reddy", Trait.SHARED_DEVICE_SECOND),
                    new MemberSpec("Divya Pillai", Trait.NORMAL))),
            new TeamSpec("Data & Analytics", "Priya Nair", "Bengaluru", 0.64, List.of(
                    new MemberSpec("Meera Joshi", Trait.VPN_ALERT),
                    new MemberSpec("Arnav Bose", Trait.NORMAL),
                    new MemberSpec("Shreya Kulkarni", Trait.NORMAL),
                    new MemberSpec("Nikhil Jain", Trait.NORMAL),
                    new MemberSpec("Ritika Saxena", Trait.NORMAL),
                    new MemberSpec("Varun Chawla", Trait.CHRONIC_LATE),
                    new MemberSpec("Tara Shetty", Trait.NORMAL),
                    new MemberSpec("Harsh Vora", Trait.NORMAL),
                    new MemberSpec("Lakshmi Subramanian", Trait.NORMAL))),
            new TeamSpec("Consulting Delivery", "Arjun Kapoor", "Gurugram", 0.46, List.of(
                    new MemberSpec("Siddharth Arora", Trait.NORMAL),
                    new MemberSpec("Nandini Bhatt", Trait.NORMAL),
                    new MemberSpec("Gaurav Sethi", Trait.NORMAL),
                    new MemberSpec("Isha Khanna", Trait.NORMAL),
                    new MemberSpec("Mohit Bansal", Trait.FREQUENT_ABSENCE),
                    new MemberSpec("Simran Kaur", Trait.NORMAL),
                    new MemberSpec("Rajat Ahuja", Trait.NORMAL),
                    new MemberSpec("Pallavi Mishra", Trait.NORMAL),
                    new MemberSpec("Yash Agarwal", Trait.NORMAL),
                    new MemberSpec("Aisha Qureshi", Trait.NORMAL))),
            new TeamSpec("Finance Operations", "Sneha Iyer", "Mumbai", 0.68, List.of(
                    new MemberSpec("Omkar Patil", Trait.NORMAL),
                    new MemberSpec("Ruchi Shah", Trait.NORMAL),
                    new MemberSpec("Tejas Kulkarni", Trait.NORMAL),
                    new MemberSpec("Farah Sheikh", Trait.NORMAL),
                    new MemberSpec("Kunal Deshmukh", Trait.SHORT_HOURS),
                    new MemberSpec("Priyanka Naik", Trait.NORMAL),
                    new MemberSpec("Vivek Rane", Trait.NORMAL),
                    new MemberSpec("Zoya Merchant", Trait.NORMAL))));

    private final UserRepository users;
    private final TeamRepository teams;
    private final OfficeService officeService;
    private final AttendanceSessionRepository sessions;
    private final AttendanceEventRepository events;
    private final DailyAttendanceRepository daily;
    private final IntegrityAlertRepository alerts;
    private final DeviceRepository devices;
    private final PasswordEncoder passwordEncoder;
    private final PolicyProperties policy;
    private final TransactionTemplate transactions;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final Random random = new Random(42);

    public DemoDataSeeder(UserRepository users, TeamRepository teams, OfficeService officeService,
                          AttendanceSessionRepository sessions, AttendanceEventRepository events,
                          DailyAttendanceRepository daily, IntegrityAlertRepository alerts, DeviceRepository devices,
                          PasswordEncoder passwordEncoder, PolicyProperties policy, TransactionTemplate transactions,
                          JdbcTemplate jdbc, Clock clock) {
        this.users = users;
        this.teams = teams;
        this.officeService = officeService;
        this.sessions = sessions;
        this.events = events;
        this.daily = daily;
        this.alerts = alerts;
        this.devices = devices;
        this.passwordEncoder = passwordEncoder;
        this.policy = policy;
        this.transactions = transactions;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            log.info("Demo data already present; skipping seeding");
            return;
        }
        long started = System.currentTimeMillis();
        transactions.executeWithoutResult(status -> seed());
        log.info("Demo data seeded in {} ms. Log in with any of: ananya.rao{} (leadership), vikram.mehta{} (manager), "
                + "rahul.sharma{} (employee); password: {}", System.currentTimeMillis() - started, DOMAIN, DOMAIN, DOMAIN,
                PASSWORD);
    }

    private void seed() {
        Instant now = clock.instant();
        String hash = passwordEncoder.encode(PASSWORD);
        Map<String, Office> offices = officeService.allOffices().stream()
                .collect(Collectors.toMap(o -> o.getName().split(" ")[0], Function.identity()));

        users.save(new User(email("Ananya Rao"), hash, "Ananya Rao", Role.LEADERSHIP, null,
                offices.get("Bengaluru").getId(), now.minus(Duration.ofDays(400))));

        List<DailyAttendance> dailyRows = new ArrayList<>();
        for (TeamSpec spec : TEAMS) {
            Office office = offices.get(spec.office());
            User manager = users.save(new User(email(spec.manager()), hash, spec.manager(), Role.MANAGER, null,
                    office.getId(), now.minus(Duration.ofDays(400))));
            Team team = teams.save(new Team(spec.name(), manager.getId()));
            for (MemberSpec memberSpec : spec.members()) {
                User member = users.save(new User(email(memberSpec.name()), hash, memberSpec.name(), Role.EMPLOYEE,
                        team.getId(), office.getId(), now.minus(Duration.ofDays(200))));
                Behaviour behaviour = behaviour(memberSpec.trait(), spec.baseWfo());
                dailyRows.addAll(history(member, office, behaviour, memberSpec.trait(), manager));
                seedDevices(member, memberSpec.trait(), now);
            }
        }
        daily.saveAll(dailyRows);
        scaleOfficeCapacity();
    }

    private Behaviour behaviour(Trait trait, double teamWfo) {
        Behaviour base = new Behaviour(clamp(teamWfo + (random.nextDouble() - 0.5) * 0.16), 0.02, 0.05, 8.6);
        return switch (trait) {
            case CHRONIC_LATE -> new Behaviour(base.wfo(), base.absent(), 0.55, base.officeHours());
            case FREQUENT_ABSENCE -> new Behaviour(base.wfo(), 0.2, base.late(), base.officeHours());
            case ALWAYS_REMOTE -> base.withWfo(0.06);
            case SHORT_HOURS -> new Behaviour(base.wfo(), base.absent(), base.late(), 3.0);
            case DEMO_EMPLOYEE -> new Behaviour(0.82, 0.0, 0.03, 8.7);
            default -> base;
        };
    }

    /** Generates past working days (and a partial "today") for one member. */
    private List<DailyAttendance> history(User user, Office office, Behaviour b, Trait trait, User manager) {
        LocalDate today = LocalDate.now(clock.withZone(office.zoneId()));
        List<LocalDate> recentWorkdays = today.minusDays(HISTORY_DAYS).datesUntil(today)
                .filter(policy::isWorkingDay)
                .sorted(Comparator.reverseOrder())
                .toList();
        List<DailyAttendance> rows = new ArrayList<>();
        for (int back = HISTORY_DAYS; back >= 0; back--) {
            LocalDate day = today.minusDays(back);
            if (!policy.isWorkingDay(day)) {
                continue;
            }
            boolean isToday = back == 0;
            if (isToday && (trait == Trait.DEMO_EMPLOYEE || trait == Trait.INTEGRITY_RISK)) {
                continue; // leave today empty so the demo user can check in themselves
            }
            List<AttendanceSession> daySessions = new ArrayList<>();
            boolean planted = plantIntegrityCase(user, office, trait, recentWorkdays.indexOf(day), day, manager,
                    daySessions);
            if (!planted) {
                if (random.nextDouble() < b.absent()) {
                    if (!isToday) {
                        rows.add(row(user, day, office, List.of()));
                    }
                    continue;
                }
                AttendanceSession session = normalDay(user, office, b, day, isToday);
                if (session == null) {
                    continue; // today, and this person has not started yet
                }
                daySessions.add(sessions.save(session));
            }
            rows.add(row(user, day, office, daySessions));
        }
        return rows;
    }

    private AttendanceSession normalDay(User user, Office office, Behaviour b, LocalDate day, boolean isToday) {
        boolean inOffice = random.nextDouble() < b.wfo();
        boolean late = random.nextDouble() < b.late();
        LocalTime start = late
                ? office.getWorkStart().plusMinutes(office.getGraceMinutes() + 5 + random.nextInt(70))
                : office.getWorkStart().minusMinutes(25).plusMinutes(random.nextInt(38));
        double hours = Math.max(1, (inOffice ? b.officeHours() : 8.3) + random.nextGaussian() * 0.5);
        Instant startedAt = day.atTime(start).atZone(office.zoneId()).toInstant();
        Instant endedAt = startedAt.plus(Duration.ofMinutes((long) (hours * 60)));
        Instant now = clock.instant();
        if (isToday && startedAt.isAfter(now)) {
            return null;
        }
        TrustLevel trust = inOffice ? (office.isNetworkRequired() || random.nextDouble() < 0.6 ? TrustLevel.HIGH
                : TrustLevel.MEDIUM) : null;
        AttendanceSession session = new AttendanceSession(user.getId(), day, inOffice ? WorkMode.WFO : WorkMode.WFH,
                inOffice ? office.getId() : null, startedAt, trust, ReviewStatus.NOT_REQUIRED);
        if (isToday) {
            Instant lastSeen = startedAt.plus(Duration.ofMinutes(20 + random.nextInt(160)));
            session.heartbeat(lastSeen.isAfter(now) ? now : lastSeen); // still open: at work right now
        } else {
            session.close(endedAt);
        }
        return session;
    }

    /**
     * Sameer: two check-ins with fake GPS (rejected) and one awaiting review on the last working day.
     * Meera: a VPN check-in awaiting review on the last working day.
     *
     * @param workdaysAgo 0 = the most recent past working day, 1 = the one before, ... (-1 for today)
     */
    private boolean plantIntegrityCase(User user, Office office, Trait trait, int workdaysAgo, LocalDate day,
                                       User manager, List<AttendanceSession> out) {
        boolean sameer = trait == Trait.INTEGRITY_RISK && (workdaysAgo == 0 || workdaysAgo == 3 || workdaysAgo == 8);
        boolean meera = trait == Trait.VPN_ALERT && workdaysAgo == 0;
        if (!sameer && !meera) {
            return false;
        }
        boolean open = workdaysAgo == 0;
        RiskSignal signal = meera ? RiskSignal.VPN_NETWORK : RiskSignal.NETWORK_MISMATCH;
        Instant start = day.atTime(office.getWorkStart().minusMinutes(5)).atZone(office.zoneId()).toInstant();
        AttendanceSession session = new AttendanceSession(user.getId(), day, WorkMode.WFO, office.getId(), start,
                TrustLevel.LOW, ReviewStatus.PENDING);
        session.close(start.plus(Duration.ofHours(8)));
        if (!open) {
            session.rejectReview();
        }
        session = sessions.save(session);
        AttendanceEvent event = events.save(new AttendanceEvent(user.getId(), EventType.CHECK_IN, start)
                .session(session.getId())
                .office(office.getId(), 40)
                .network(meera ? NetworkType.VPN : NetworkType.OTHER)
                .accuracy(meera ? 15.0 : 1.0)
                .trust(TrustLevel.LOW, List.of(signal.name())));
        IntegrityAlert alert = new IntegrityAlert(user.getId(), user.getTeamId(), session.getId(), event.getId(),
                List.of(signal.name()), ReasonFormatter.explain(Set.of(signal), office.getName(), true, 40), start);
        if (!open) {
            alert.resolve(false, manager.getId(), "No badge entry or colleague confirmation for that day",
                    start.plus(Duration.ofDays(1)));
        }
        alerts.save(alert);
        out.add(session);
        return true;
    }

    /**
     * The reference offices are sized for a real site (hundreds of desks) but the demo organisation has
     * 37 people, which would make utilisation read as ~3%. Scale desks to the demo headcount (with the
     * usual hybrid desk-sharing ratio) so the leadership view is meaningful. Demo database only.
     */
    private void scaleOfficeCapacity() {
        Map<String, Integer> desks = Map.of("Bengaluru", 18, "Gurugram", 8, "Mumbai", 8);
        officeService.allOffices().forEach(office -> jdbc.update("update office set capacity = ? where id = ?",
                desks.get(office.getName().split(" ")[0]), office.getId()));
    }

    private void seedDevices(User member, Trait trait, Instant now) {
        switch (trait) {
            case PENDING_DEVICE -> {
                devices.save(new Device(member.getId(), newPublicKey(), "demo-ishaan-phone", "Galaxy S23",
                        DeviceStatus.ACTIVE, false, now.minus(Duration.ofDays(150))));
                devices.save(new Device(member.getId(), newPublicKey(), "demo-ishaan-new-phone", "Pixel 9 (new phone)",
                        DeviceStatus.PENDING_APPROVAL, false, now.minus(Duration.ofHours(3))));
            }
            case SHARED_DEVICE_OWNER -> devices.save(new Device(member.getId(), newPublicKey(), "demo-shared-tablet",
                    "Team tablet", DeviceStatus.ACTIVE, false, now.minus(Duration.ofDays(90))));
            case SHARED_DEVICE_SECOND -> devices.save(new Device(member.getId(), newPublicKey(), "demo-shared-tablet",
                    "Team tablet", DeviceStatus.PENDING_APPROVAL, true, now.minus(Duration.ofHours(1))));
            default -> {
                // other members register their device on first login (trust on first use)
            }
        }
    }

    private DailyAttendance row(User user, LocalDate day, Office office, List<AttendanceSession> daySessions) {
        DailyAttendance row = new DailyAttendance(user.getId(), day);
        row.apply(DailyStatusCalculator.calculate(daySessions.stream().map(AttendanceSession::toFacts).toList(),
                office.zoneId(), office.getWorkStart(), office.getGraceMinutes()), clock.instant());
        return row;
    }

    private static String newPublicKey() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec("secp256r1"));
            return Base64.getEncoder().encodeToString(generator.generateKeyPair().getPublic().getEncoded());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String email(String fullName) {
        return fullName.toLowerCase().replace(' ', '.') + DOMAIN;
    }

    private static double clamp(double value) {
        return Math.max(0.05, Math.min(0.95, value));
    }
}
