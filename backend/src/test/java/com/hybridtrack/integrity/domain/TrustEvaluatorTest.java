package com.hybridtrack.integrity.domain;

import static com.hybridtrack.integrity.domain.RiskSignal.CLOCK_SKEW;
import static com.hybridtrack.integrity.domain.RiskSignal.IMPOSSIBLE_TRAVEL;
import static com.hybridtrack.integrity.domain.RiskSignal.NETWORK_MISMATCH;
import static com.hybridtrack.integrity.domain.RiskSignal.SHARED_DEVICE;
import static com.hybridtrack.integrity.domain.RiskSignal.STATIC_COORDINATES;
import static com.hybridtrack.integrity.domain.RiskSignal.VPN_NETWORK;
import static com.hybridtrack.office.domain.NetworkType.OFFICE_LAN;
import static com.hybridtrack.office.domain.NetworkType.OTHER;
import static com.hybridtrack.office.domain.NetworkType.VPN;
import static org.assertj.core.api.Assertions.assertThat;

import com.hybridtrack.integrity.domain.TrustEvaluator.Assessment;
import com.hybridtrack.integrity.domain.TrustEvaluator.Input;
import com.hybridtrack.office.domain.NetworkType;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** One test per row of the decision table in DESIGN.md §10.4. */
class TrustEvaluatorTest {

    private static Assessment evaluate(boolean gpsInside, NetworkType network, boolean networkMatches,
                                       boolean officeRequiresNetwork, RiskSignal... signals) {
        return TrustEvaluator.evaluate(new Input(gpsInside, network, networkMatches, officeRequiresNetwork, Set.of(signals)));
    }

    @Test
    @DisplayName("GPS inside + own office LAN + no signals -> HIGH")
    void gpsAndOfficeNetworkAgree() {
        Assessment a = evaluate(true, OFFICE_LAN, true, true);
        assertThat(a.claimsOfficePresence()).isTrue();
        assertThat(a.trust()).isEqualTo(TrustLevel.HIGH);
        assertThat(a.signals()).isEmpty();
    }

    @Test
    @DisplayName("GPS inside + office LAN + soft signal -> MEDIUM (still credited)")
    void softSignalDowngradesToMedium() {
        Assessment a = evaluate(true, OFFICE_LAN, true, true, CLOCK_SKEW);
        assertThat(a.trust()).isEqualTo(TrustLevel.MEDIUM);
        assertThat(a.trust().isCredited()).isTrue();
        assertThat(a.signals()).containsExactly(CLOCK_SKEW);
    }

    @Test
    @DisplayName("GPS inside + mobile data, office allows it -> MEDIUM")
    void mobileDataAllowedByOffice() {
        assertThat(evaluate(true, OTHER, false, false).trust()).isEqualTo(TrustLevel.MEDIUM);
    }

    @Test
    @DisplayName("Fake GPS from home: GPS inside + non-office network, office requires LAN -> LOW + NETWORK_MISMATCH")
    void spoofedGpsFromHomeIsFlagged() {
        Assessment a = evaluate(true, OTHER, false, true);
        assertThat(a.trust()).isEqualTo(TrustLevel.LOW);
        assertThat(a.signals()).containsExactly(NETWORK_MISMATCH);
    }

    @Test
    @DisplayName("Corporate VPN from home: GPS inside + VPN -> LOW + VPN_NETWORK (even if office allows mobile data)")
    void vpnNeverProvesPresence() {
        Assessment a = evaluate(true, VPN, false, false);
        assertThat(a.trust()).isEqualTo(TrustLevel.LOW);
        assertThat(a.signals()).containsExactly(VPN_NETWORK);
    }

    @Test
    @DisplayName("GPS inside office A but on office B's LAN -> LOW + NETWORK_MISMATCH")
    void anotherOfficesNetworkIsAMismatch() {
        Assessment a = evaluate(true, OFFICE_LAN, false, false);
        assertThat(a.trust()).isEqualTo(TrustLevel.LOW);
        assertThat(a.signals()).containsExactly(NETWORK_MISMATCH);
    }

    @Test
    @DisplayName("Office LAN but GPS outside -> LOW + NETWORK_MISMATCH")
    void officeNetworkWithoutGpsIsContradictory() {
        Assessment a = evaluate(false, OFFICE_LAN, true, true);
        assertThat(a.claimsOfficePresence()).isTrue();
        assertThat(a.trust()).isEqualTo(TrustLevel.LOW);
        assertThat(a.signals()).containsExactly(NETWORK_MISMATCH);
    }

    @Test
    @DisplayName("Hard signal overrides otherwise perfect evidence -> LOW")
    void hardSignalForcesLow() {
        assertThat(evaluate(true, OFFICE_LAN, true, true, IMPOSSIBLE_TRAVEL).trust()).isEqualTo(TrustLevel.LOW);
        assertThat(evaluate(true, OFFICE_LAN, true, true, SHARED_DEVICE).trust()).isEqualTo(TrustLevel.LOW);
    }

    @Test
    @DisplayName("STATIC_COORDINATES is soft: indoor Wi-Fi positioning can repeat fixes")
    void staticCoordinatesIsOnlySoft() {
        assertThat(evaluate(true, OFFICE_LAN, true, true, STATIC_COORDINATES).trust()).isEqualTo(TrustLevel.MEDIUM);
    }

    @Test
    @DisplayName("GPS outside + non-office network -> not an office claim")
    void awayFromOfficeIsNotAClaim() {
        Assessment home = evaluate(false, OTHER, false, true);
        Assessment vpn = evaluate(false, VPN, false, true);
        assertThat(home.claimsOfficePresence()).isFalse();
        assertThat(home.trust()).isNull();
        assertThat(vpn.claimsOfficePresence()).isFalse();
    }
}
