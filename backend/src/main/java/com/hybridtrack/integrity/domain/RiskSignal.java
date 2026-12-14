package com.hybridtrack.integrity.domain;

/**
 * Independent pieces of evidence that a presence claim may not be genuine.
 * HARD signals make the claim LOW trust (manager review). SOFT signals only downgrade HIGH to MEDIUM:
 * they have innocent explanations often enough that flagging people for them would be unfair.
 */
public enum RiskSignal {
    NETWORK_MISMATCH(true),
    VPN_NETWORK(true),
    IMPOSSIBLE_TRAVEL(true),
    SHARED_DEVICE(true),
    CLOCK_SKEW(false),
    SUSPICIOUS_ACCURACY(false),
    /** Soft on purpose: Wi-Fi based indoor positioning can legitimately return identical fixes. */
    STATIC_COORDINATES(false);

    private final boolean hard;

    RiskSignal(boolean hard) {
        this.hard = hard;
    }

    public boolean isHard() {
        return hard;
    }
}
