package com.hybridtrack.device;

import com.hybridtrack.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A browser installation bound to one user. Its private key never leaves the browser
 * (non-extractable WebCrypto key); we store only the public key.
 *
 * <p>The {@code lastPing*} fields hold the previous ping's outcome for plausibility checks
 * (impossible travel, identical coordinates). They are overwritten on every ping and hold no
 * raw coordinates, only the nearest office, the distance to it, and a salted hash.
 */
@Entity
@Table(name = "device")
public class Device extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "public_key", nullable = false)
    private String publicKey;

    @Column(name = "installation_id", nullable = false)
    private String installationId;

    @Column(nullable = false)
    private String label;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeviceStatus status;

    /** True if this browser installation was already bound to a different user when registered. */
    @Column(name = "shared_installation", nullable = false)
    private boolean sharedInstallation;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "decided_by")
    private UUID decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "last_ping_at")
    private Instant lastPingAt;

    @Column(name = "last_ping_office_id")
    private UUID lastPingOfficeId;

    @Column(name = "last_ping_distance_m")
    private Integer lastPingDistanceM;

    @Column(name = "last_location_hash")
    private String lastLocationHash;

    @Column(name = "static_repeat_count", nullable = false)
    private int staticRepeatCount;

    protected Device() {
    }

    public Device(UUID userId, String publicKey, String installationId, String label, DeviceStatus status,
                  boolean sharedInstallation, Instant createdAt) {
        this.userId = userId;
        this.publicKey = publicKey;
        this.installationId = installationId;
        this.label = label;
        this.status = status;
        this.sharedInstallation = sharedInstallation;
        this.createdAt = createdAt;
    }

    public void approve(UUID approverId, Instant at) {
        this.status = DeviceStatus.ACTIVE;
        this.sharedInstallation = false; // manager has acknowledged the shared installation
        this.decidedBy = approverId;
        this.decidedAt = at;
    }

    public void reject(UUID approverId, Instant at) {
        this.status = DeviceStatus.REJECTED;
        this.decidedBy = approverId;
        this.decidedAt = at;
    }

    /**
     * Stores this ping's outcome for the next plausibility check and returns how many consecutive
     * pings (including this one) reported exactly the same coordinates.
     */
    public int recordPing(Instant at, UUID officeId, int distanceM, String locationHash) {
        staticRepeatCount = locationHash.equals(lastLocationHash) ? staticRepeatCount + 1 : 1;
        lastPingAt = at;
        lastPingOfficeId = officeId;
        lastPingDistanceM = distanceM;
        lastLocationHash = locationHash;
        return staticRepeatCount;
    }

    public boolean isActive() {
        return status == DeviceStatus.ACTIVE;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getPublicKey() {
        return publicKey;
    }

    public String getInstallationId() {
        return installationId;
    }

    public String getLabel() {
        return label;
    }

    public DeviceStatus getStatus() {
        return status;
    }

    public boolean isSharedInstallation() {
        return sharedInstallation;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastPingAt() {
        return lastPingAt;
    }

    public UUID getLastPingOfficeId() {
        return lastPingOfficeId;
    }

    public Integer getLastPingDistanceM() {
        return lastPingDistanceM;
    }
}
