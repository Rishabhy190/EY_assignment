package com.hybridtrack.integrity.domain;

import com.hybridtrack.office.domain.NetworkType;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Decides whether a ping claims office presence and how much to trust it. A pure function of its
 * input; the full decision table is in DESIGN.md §10.4 and is covered row by row by unit tests.
 *
 * <p>Principle: GPS alone is easy to fake, so office presence needs two independent proofs
 * (GPS inside the fence AND the office's own network). Disagreement is not auto-rejected; it is
 * marked LOW and sent to the manager with reasons.
 */
public final class TrustEvaluator {

    /**
     * @param gpsInside              GPS fix is INSIDE the candidate office's radius
     * @param network                classification of the request's public IP
     * @param networkMatchesOffice   the OFFICE_LAN range belongs to the candidate office
     * @param officeRequiresNetwork  the office's policy: GPS without office network goes to review
     * @param contextSignals         plausibility signals computed beforehand (travel, clock, device…)
     */
    public record Input(boolean gpsInside, NetworkType network, boolean networkMatchesOffice,
                        boolean officeRequiresNetwork, Set<RiskSignal> contextSignals) {
    }

    /** {@code trust} is null when the ping does not claim office presence at all. */
    public record Assessment(boolean claimsOfficePresence, TrustLevel trust, Set<RiskSignal> signals) {
    }

    private TrustEvaluator() {
    }

    public static Assessment evaluate(Input in) {
        EnumSet<RiskSignal> signals = EnumSet.noneOf(RiskSignal.class);
        signals.addAll(in.contextSignals());
        boolean onOfficeLan = in.network() == NetworkType.OFFICE_LAN;

        TrustLevel base;
        if (in.gpsInside()) {
            if (onOfficeLan && in.networkMatchesOffice()) {
                base = TrustLevel.HIGH;
            } else if (in.network() == NetworkType.VPN) {
                signals.add(RiskSignal.VPN_NETWORK);
                base = TrustLevel.LOW;
            } else if (onOfficeLan || in.officeRequiresNetwork()) {
                // another office's LAN, or no office network where this office requires it
                signals.add(RiskSignal.NETWORK_MISMATCH);
                base = TrustLevel.LOW;
            } else {
                base = TrustLevel.MEDIUM; // office explicitly allows mobile-data check-ins
            }
        } else if (onOfficeLan) {
            // network says "office" but GPS says elsewhere: contradictory evidence
            signals.add(RiskSignal.NETWORK_MISMATCH);
            base = TrustLevel.LOW;
        } else {
            return new Assessment(false, null, Collections.unmodifiableSet(signals));
        }

        TrustLevel trust = base;
        if (signals.stream().anyMatch(RiskSignal::isHard)) {
            trust = TrustLevel.LOW;
        } else if (trust == TrustLevel.HIGH && !signals.isEmpty()) {
            trust = TrustLevel.MEDIUM;
        }
        return new Assessment(true, trust, Collections.unmodifiableSet(signals));
    }
}
