package com.hybridtrack.integrity.domain;

/** Confidence that an office-presence claim is genuine. */
public enum TrustLevel {
    /** GPS inside + office network + no risk signals. Auto-credited. */
    HIGH,
    /** Credited, but with weaker evidence (soft signal, or an office that allows mobile data). */
    MEDIUM,
    /** Conflicting evidence. Not credited until a manager approves it. */
    LOW;

    public boolean isCredited() {
        return this != LOW;
    }
}
