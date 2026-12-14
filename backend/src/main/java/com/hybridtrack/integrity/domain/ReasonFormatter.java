package com.hybridtrack.integrity.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Turns risk signals into plain-language reasons shown to the reviewing manager. */
public final class ReasonFormatter {

    private ReasonFormatter() {
    }

    public static List<String> explain(Set<RiskSignal> signals, String officeName, boolean gpsInside, int distanceM) {
        List<String> reasons = new ArrayList<>();
        for (RiskSignal signal : signals) {
            reasons.add(switch (signal) {
                case NETWORK_MISMATCH -> gpsInside
                        ? "GPS placed the device inside " + officeName + ", but the request did not come from that office's network"
                        : "The request came from the " + officeName + " office network, but GPS placed the device " + distanceM + " m away";
                case VPN_NETWORK -> "The request came through the corporate VPN while claiming to be in " + officeName;
                case IMPOSSIBLE_TRAVEL -> "The device moved faster than physically plausible since its previous ping";
                case SHARED_DEVICE -> "This browser installation is also registered to another employee";
                case CLOCK_SKEW -> "The device clock differs noticeably from server time";
                case SUSPICIOUS_ACCURACY -> "The reported GPS accuracy is unrealistically precise (typical of spoofing tools)";
                case STATIC_COORDINATES -> "Exactly the same coordinates were reported repeatedly";
            });
        }
        return reasons;
    }
}
