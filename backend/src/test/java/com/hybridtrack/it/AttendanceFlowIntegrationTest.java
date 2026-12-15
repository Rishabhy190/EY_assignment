package com.hybridtrack.it;

import static com.hybridtrack.it.TestFixtures.BLR_LAT;
import static com.hybridtrack.it.TestFixtures.BLR_LNG;
import static com.hybridtrack.it.TestFixtures.BLR_OFFICE_IP;
import static com.hybridtrack.it.TestFixtures.HOME_IP;
import static com.hybridtrack.it.TestFixtures.MOBILE_IP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.hybridtrack.it.TestFixtures.Actor;
import com.hybridtrack.it.TestFixtures.Org;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** End-to-end attendance flows, including the anti-cheat paths. */
class AttendanceFlowIntegrationTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("GPS inside + office Wi-Fi + signed ping => checked in with HIGH trust, day is WFO")
    void officeCheckInIsHighTrust() throws Exception {
        Actor member = fixtures.newOrg().member();
        fixtures.ping(member, "PRESENCE", BLR_LAT, BLR_LNG, BLR_OFFICE_IP)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("CHECKED_IN"))
                .andExpect(jsonPath("$.trustLevel").value("HIGH"))
                .andExpect(jsonPath("$.todayStatus").value("WFO"));

        // a second ping is a heartbeat on the same session
        fixtures.ping(member, "PRESENCE", BLR_LAT, BLR_LNG, BLR_OFFICE_IP)
                .andExpect(jsonPath("$.outcome").value("PRESENCE_CONFIRMED"));
    }

    @Autowired
    MeterRegistry meters;

    @Test
    @DisplayName("Replaying a captured ping is rejected (nonce is single-use) and counted as a security metric")
    void replayIsRejected() throws Exception {
        double replaysBefore = meters.counter("hybridtrack.pings.rejected", "reason", "INVALID_CHALLENGE").count();
        Actor member = fixtures.newOrg().member();
        String body = fixtures.pingBody(member, "PRESENCE", BLR_LAT, BLR_LNG, 15);
        String signature = TestFixtures.sign(member.keys(), body);
        fixtures.sendPing(member, body, signature, BLR_OFFICE_IP).andExpect(status().isOk());
        fixtures.sendPing(member, body, signature, BLR_OFFICE_IP)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CHALLENGE"))
                .andExpect(header().exists("X-Request-Id"));
        assertThat(meters.counter("hybridtrack.pings.rejected", "reason", "INVALID_CHALLENGE").count())
                .isEqualTo(replaysBefore + 1);
    }

    @Test
    @DisplayName("Editing a signed body (e.g. moving the coordinates) breaks the signature")
    void tamperedBodyIsRejected() throws Exception {
        Actor member = fixtures.newOrg().member();
        String body = fixtures.pingBody(member, "PRESENCE", 12.99, 77.70, 15); // signed at home
        String signature = TestFixtures.sign(member.keys(), body);
        String tampered = body.replace("12.99", String.valueOf(BLR_LAT)).replace("77.7", String.valueOf(BLR_LNG));
        fixtures.sendPing(member, tampered, signature, BLR_OFFICE_IP)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_SIGNATURE"));
    }

    @Test
    @DisplayName("A script without the device key cannot ping (unsigned or signed by another key)")
    void unsignedOrForeignSignatureIsRejected() throws Exception {
        Actor member = fixtures.newOrg().member();
        String body = fixtures.pingBody(member, "PRESENCE", BLR_LAT, BLR_LNG, 15);
        fixtures.sendPing(member, body, null, BLR_OFFICE_IP).andExpect(status().isUnauthorized());

        String body2 = fixtures.pingBody(member, "PRESENCE", BLR_LAT, BLR_LNG, 15);
        fixtures.sendPing(member, body2, TestFixtures.sign(TestFixtures.newKeyPair(), body2), BLR_OFFICE_IP)
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Buddy punching: a device not registered to the user is refused")
    void unknownDeviceIsRefused() throws Exception {
        Actor member = fixtures.newOrg().member();
        Actor impostor = new Actor(member.user(), member.token(), TestFixtures.newKeyPair(), UUID.randomUUID());
        fixtures.ping(impostor, "PRESENCE", BLR_LAT, BLR_LNG, BLR_OFFICE_IP)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_NOT_APPROVED"));
    }

    @Test
    @DisplayName("Fake GPS from home => pending review with reasons; manager approval credits the day")
    void spoofedGpsGoesToManagerReview() throws Exception {
        Org org = fixtures.newOrg();
        fixtures.ping(org.member(), "PRESENCE", BLR_LAT, BLR_LNG, HOME_IP)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.trustLevel").value("LOW"))
                .andExpect(jsonPath("$.signals[0]").value("NETWORK_MISMATCH"))
                .andExpect(jsonPath("$.todayStatus").value("PENDING_REVIEW"));

        JsonNode queue = fixtures.read(fixtures.getAs(org.manager(),
                "/api/v1/teams/" + org.team().getId() + "/integrity-alerts?status=OPEN"));
        assertThat(queue).hasSize(1);
        assertThat(queue.get(0).get("reasons").get(0).asText()).contains("did not come from that office's network");

        fixtures.postAs(org.manager(), "/api/v1/integrity-alerts/" + queue.get(0).get("id").asText() + "/resolve",
                        "{\"decision\":\"APPROVE\",\"note\":\"Confirmed with badge log\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        fixtures.getAs(org.member(), "/api/v1/attendance/me/today")
                .andExpect(jsonPath("$.status").value("WFO"));
    }

    @Test
    @DisplayName("Corporate VPN never proves office presence")
    void vpnIsFlagged() throws Exception {
        Actor member = fixtures.newOrg().member();
        fixtures.ping(member, "PRESENCE", BLR_LAT, BLR_LNG, "198.51.100.10")
                .andExpect(jsonPath("$.outcome").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.signals[0]").value("VPN_NETWORK"));
    }

    @Test
    @DisplayName("Leaving the geofence checks out; WFH can only be started away from the office")
    void checkOutAndWfhRules() throws Exception {
        Actor member = fixtures.newOrg().member();
        fixtures.ping(member, "PRESENCE", BLR_LAT, BLR_LNG, BLR_OFFICE_IP).andExpect(jsonPath("$.outcome").value("CHECKED_IN"));
        fixtures.ping(member, "START_WFH", BLR_LAT, BLR_LNG, BLR_OFFICE_IP)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AT_OFFICE"));
        fixtures.ping(member, "PRESENCE", BLR_LAT + 0.009, BLR_LNG, MOBILE_IP) // ~1 km away
                .andExpect(jsonPath("$.outcome").value("CHECKED_OUT"));
        fixtures.ping(member, "START_WFH", BLR_LAT + 0.009, BLR_LNG, MOBILE_IP)
                .andExpect(jsonPath("$.outcome").value("WFH_STARTED"))
                .andExpect(jsonPath("$.todayStatus").value("WFO")); // office earlier today still wins
    }

    @Test
    @DisplayName("Pinging from another office checks out of the first and evaluates a check-in there (teleport is flagged)")
    void movingToAnotherOfficeIsEvaluatedInTheSamePing() throws Exception {
        Actor member = fixtures.newOrg().member();
        fixtures.ping(member, "PRESENCE", BLR_LAT, BLR_LNG, BLR_OFFICE_IP).andExpect(jsonPath("$.outcome").value("CHECKED_IN"));
        // Gurugram office (V2 reference data) on its own Wi-Fi seconds later: ~1,700 km away.
        fixtures.ping(member, "PRESENCE", 28.4949, 77.0887, "203.0.113.70")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.officeName").value("Gurugram - Cyber City"))
                .andExpect(jsonPath("$.signals[0]").value("IMPOSSIBLE_TRAVEL"))
                .andExpect(jsonPath("$.todayStatus").value("WFO")); // the Bengaluru stint stays credited
    }

    @Test
    @DisplayName("Arriving at the office ends a WFH stint and checks in (both credited and review paths)")
    void arrivingAtOfficeEndsWfh() throws Exception {
        // Regression: closing WFH and opening an office session in one transaction must not trip the
        // event -> session FK, whatever order Hibernate batches the inserts in (V4 migration).
        // Home ~900 m away: outside the geofence, but close enough that no impossible-travel flag is raised.
        Actor credited = fixtures.newOrg().member();
        fixtures.ping(credited, "START_WFH", BLR_LAT + 0.008, BLR_LNG, HOME_IP).andExpect(jsonPath("$.outcome").value("WFH_STARTED"));
        fixtures.ping(credited, "PRESENCE", BLR_LAT, BLR_LNG, BLR_OFFICE_IP)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("CHECKED_IN"))
                .andExpect(jsonPath("$.todayStatus").value("WFO"));

        Actor flagged = fixtures.newOrg().member();
        fixtures.ping(flagged, "START_WFH", BLR_LAT + 0.008, BLR_LNG, HOME_IP).andExpect(jsonPath("$.outcome").value("WFH_STARTED"));
        fixtures.ping(flagged, "PRESENCE", BLR_LAT, BLR_LNG, HOME_IP) // office GPS from home broadband
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("PENDING_REVIEW"));
    }

    @Test
    @DisplayName("Imprecise GPS is refused as unusable, not flagged as suspicious")
    void impreciseLocationIsRefused() throws Exception {
        Actor member = fixtures.newOrg().member();
        String body = fixtures.pingBody(member, "PRESENCE", BLR_LAT, BLR_LNG, 250);
        fixtures.sendPing(member, body, TestFixtures.sign(member.keys(), body), BLR_OFFICE_IP)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("LOCATION_TOO_IMPRECISE"));
    }

    @Test
    @DisplayName("A second device needs the manager's approval, which revokes the first")
    void secondDeviceNeedsApproval() throws Exception {
        Org org = fixtures.newOrg();
        JsonNode second = fixtures.registerDevice(org.member().token(), TestFixtures.newKeyPair(), "new-phone-" + UUID.randomUUID());
        assertThat(second.get("status").asText()).isEqualTo("PENDING_APPROVAL");

        fixtures.postAs(org.manager(), "/api/v1/devices/" + second.get("id").asText() + "/approve", "{\"note\":\"new phone\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // the old device can no longer sign pings
        fixtures.ping(org.member(), "PRESENCE", BLR_LAT, BLR_LNG, BLR_OFFICE_IP)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_NOT_APPROVED"));
    }
}
