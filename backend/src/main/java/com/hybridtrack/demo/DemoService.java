package com.hybridtrack.demo;

import com.hybridtrack.common.security.CurrentUser;
import com.hybridtrack.office.Office;
import com.hybridtrack.office.OfficeNetwork;
import com.hybridtrack.office.OfficeService;
import com.hybridtrack.office.domain.NetworkType;
import com.hybridtrack.org.OrgService;
import com.hybridtrack.org.User;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Simulator scenarios and "reset my day". Being a demo-only tool, it uses SQL directly instead of
 * going through each feature's service; it is never active in production.
 */
@Service
@ConditionalOnProperty(prefix = "hybridtrack.demo", name = "enabled", havingValue = "true")
public class DemoService {

    public record Scenario(String id, String title, String description, String expectedOutcome, double latitude,
                           double longitude, double accuracyM, String clientIp, String networkLabel) {
    }

    /** RFC 5737 documentation addresses: clearly not anyone's real network. */
    static final String HOME_BROADBAND_IP = "192.0.2.50";
    static final String MOBILE_DATA_IP = "192.0.2.80";

    private final OfficeService officeService;
    private final OrgService orgService;
    private final EntityManager entityManager;
    private final Clock clock;

    public DemoService(OfficeService officeService, OrgService orgService, EntityManager entityManager, Clock clock) {
        this.officeService = officeService;
        this.orgService = orgService;
        this.entityManager = entityManager;
        this.clock = clock;
    }

    public List<Scenario> scenarios() {
        Map<String, Office> offices = officeService.allOffices().stream()
                .collect(Collectors.toMap(o -> o.getName().split(" ")[0], Function.identity()));
        Map<UUID, String> lanIps = new HashMap<>();
        String vpnIp = null;
        for (OfficeNetwork n : officeService.allNetworks()) {
            if (n.getType() == NetworkType.OFFICE_LAN) {
                lanIps.put(n.getOfficeId(), hostInRange(n.getCidr()));
            } else if (n.getType() == NetworkType.VPN) {
                vpnIp = hostInRange(n.getCidr());
            }
        }
        Office blr = offices.get("Bengaluru");
        Office ggn = offices.get("Gurugram");
        Office bom = offices.get("Mumbai");
        double homeLat = blr.getLatitude() + 0.0364;   // ~4 km north-east: a typical home location
        double homeLng = blr.getLongitude() + 0.0167;

        List<Scenario> list = new ArrayList<>();
        list.add(new Scenario("office-wifi", "Arrive at the office (office Wi-Fi)",
                "GPS inside the Bengaluru geofence and the request comes from the office network.",
                "CHECKED_IN with HIGH trust", blr.getLatitude(), blr.getLongitude(), 18, lanIps.get(blr.getId()),
                "Bengaluru office Wi-Fi"));
        list.add(new Scenario("mumbai-mobile", "At Mumbai office on mobile data",
                "Mumbai's policy allows mobile-data check-ins (network not required).",
                "CHECKED_IN with MEDIUM trust", bom.getLatitude(), bom.getLongitude(), 25, MOBILE_DATA_IP, "Mobile data"));
        list.add(new Scenario("blr-mobile", "At Bengaluru office on mobile data",
                "Bengaluru requires office Wi-Fi, so GPS alone is not enough proof.",
                "PENDING_REVIEW (NETWORK_MISMATCH)", blr.getLatitude(), blr.getLongitude(), 25, MOBILE_DATA_IP,
                "Mobile data"));
        list.add(new Scenario("fake-gps", "Fake GPS from home",
                "A mock-location app claims the office, but the request comes from home broadband.",
                "PENDING_REVIEW (NETWORK_MISMATCH)", blr.getLatitude() + 0.0003, blr.getLongitude(), 1, HOME_BROADBAND_IP,
                "Home broadband"));
        list.add(new Scenario("vpn", "Fake GPS + corporate VPN from home",
                "Trying to borrow an 'office' IP through the VPN.", "PENDING_REVIEW (VPN_NETWORK)",
                blr.getLatitude(), blr.getLongitude(), 15, vpnIp, "Corporate VPN"));
        list.add(new Scenario("home", "Working from home",
                "At home on home broadband. Presence pings say 'not at office'; use Start WFH.",
                "NOT_AT_OFFICE, then WFH_STARTED", homeLat, homeLng, 20, HOME_BROADBAND_IP, "Home broadband"));
        list.add(new Scenario("leave", "Walk out of the office",
                "About 1 km from the office: an open office session is checked out.", "CHECKED_OUT",
                blr.getLatitude() + 0.009, blr.getLongitude(), 20, MOBILE_DATA_IP, "Mobile data"));
        list.add(new Scenario("teleport", "Teleport to Gurugram",
                "Gurugram office Wi-Fi seconds after being in Bengaluru: physically impossible.",
                "PENDING_REVIEW (IMPOSSIBLE_TRAVEL)", ggn.getLatitude(), ggn.getLongitude(), 15, lanIps.get(ggn.getId()),
                "Gurugram office Wi-Fi"));
        list.add(new Scenario("imprecise", "Weak GPS signal",
                "Accuracy of 250 m is too coarse to decide anything.", "Refused: LOCATION_TOO_IMPRECISE",
                blr.getLatitude(), blr.getLongitude(), 250, lanIps.get(blr.getId()), "Bengaluru office Wi-Fi"));
        return list;
    }

    @Transactional
    public void resetToday(CurrentUser current) {
        User user = orgService.getUser(current.id());
        Office home = officeService.getOffice(user.getHomeOfficeId());
        LocalDate today = LocalDate.now(clock.withZone(home.zoneId()));
        UUID id = user.getId();
        String sessionsToday = "select s.id from attendance_session s where s.user_id = :u and s.work_date = :d";
        entityManager.createNativeQuery("delete from integrity_alert where session_id in (" + sessionsToday + ")")
                .setParameter("u", id).setParameter("d", today).executeUpdate();
        entityManager.createNativeQuery("delete from attendance_event where session_id in (" + sessionsToday + ")")
                .setParameter("u", id).setParameter("d", today).executeUpdate();
        entityManager.createNativeQuery("delete from attendance_session where user_id = :u and work_date = :d")
                .setParameter("u", id).setParameter("d", today).executeUpdate();
        entityManager.createNativeQuery("delete from daily_attendance where user_id = :u and work_date = :d")
                .setParameter("u", id).setParameter("d", today).executeUpdate();
        entityManager.createNativeQuery("""
                        update device set last_ping_at = null, last_ping_office_id = null, last_ping_distance_m = null,
                                          last_location_hash = null, static_repeat_count = 0
                        where user_id = :u""")
                .setParameter("u", id).executeUpdate();
    }

    /** A host address inside an IPv4 CIDR (network address + 10). */
    static String hostInRange(String cidr) {
        String[] octets = cidr.split("/")[0].split("\\.");
        octets[3] = String.valueOf(Integer.parseInt(octets[3]) + 10);
        return String.join(".", octets);
    }
}
