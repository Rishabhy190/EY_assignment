package com.hybridtrack.attendance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A single-use challenge for one ping. Stored in the database (not in memory) so that any API
 * instance can verify it: the service stays stateless and horizontally scalable.
 */
@Entity
@Table(name = "ping_nonce")
public class PingNonce {

    @Id
    private String nonce;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected PingNonce() {
    }

    public PingNonce(String nonce, UUID userId, Instant expiresAt) {
        this.nonce = nonce;
        this.userId = userId;
        this.expiresAt = expiresAt;
    }

    public String getNonce() {
        return nonce;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
