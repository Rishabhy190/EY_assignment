package com.hybridtrack.org;

import com.hybridtrack.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * An employee account. Relationships are held as ids (team, home office) rather than JPA
 * associations: it keeps aggregates small, avoids lazy-loading surprises and makes queries explicit.
 */
@Entity
@Table(name = "app_user")
public class User extends BaseEntity {

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    /** Team the user belongs to as a member; null for managers and leadership. */
    @Column(name = "team_id")
    private UUID teamId;

    /** Office whose time zone and start time apply to this user. */
    @Column(name = "home_office_id", nullable = false)
    private UUID homeOfficeId;

    @Column(name = "failed_logins", nullable = false)
    private int failedLogins;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected User() {
    }

    public User(String email, String passwordHash, String fullName, Role role, UUID teamId, UUID homeOfficeId,
                Instant createdAt) {
        this.email = email.toLowerCase();
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.role = role;
        this.teamId = teamId;
        this.homeOfficeId = homeOfficeId;
        this.createdAt = createdAt;
    }

    public boolean isLocked(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    /** Counts a failed login; locks the account after {@code maxAttempts} consecutive failures. */
    public void registerFailedLogin(Instant now, int maxAttempts, Duration lockout) {
        failedLogins++;
        if (failedLogins >= maxAttempts) {
            lockedUntil = now.plus(lockout);
            failedLogins = 0;
        }
    }

    public void registerSuccessfulLogin() {
        failedLogins = 0;
        lockedUntil = null;
    }

    public void assignTeam(UUID teamId) {
        this.teamId = teamId;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public Role getRole() {
        return role;
    }

    public UUID getTeamId() {
        return teamId;
    }

    public UUID getHomeOfficeId() {
        return homeOfficeId;
    }

    public Instant getLockedUntil() {
        return lockedUntil;
    }
}
