package com.hybridtrack.auth;

import com.hybridtrack.common.audit.AuditService;
import com.hybridtrack.common.error.ApiException;
import com.hybridtrack.common.security.RateLimitProperties;
import com.hybridtrack.common.security.RateLimiter;
import com.hybridtrack.common.security.SecurityProperties;
import com.hybridtrack.org.OrgService;
import com.hybridtrack.org.User;
import com.hybridtrack.org.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Password login with brute-force protection:
 * per-IP and per-account rate limits, account lockout after repeated failures, a constant-time
 * response for unknown emails, and one generic error message that never reveals which part was wrong.
 * <p>
 * Trade-off: unknown emails and wrong passwords return the same 401. A locked account answers 423
 * so the user knows to wait, which reveals that the email exists after 5 failed attempts.
 * The per-IP and per-email rate limits bound how far this can be used to enumerate accounts.
 */
@Service
public class AuthService {

    public record Session(User user, TokenService.AccessToken accessToken, String refreshToken) {
    }

    private static final String INVALID_CREDENTIALS = "Invalid email or password";

    private final UserRepository users;
    private final OrgService orgService;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final RateLimiter rateLimiter;
    private final RateLimitProperties rateLimits;
    private final SecurityProperties security;
    private final AuditService audit;
    private final Clock clock;
    /** Hash of a random value, used to spend the same BCrypt time when the email does not exist. */
    private final String dummyHash;

    public AuthService(UserRepository users, OrgService orgService, PasswordEncoder passwordEncoder,
                       TokenService tokenService, RateLimiter rateLimiter, RateLimitProperties rateLimits,
                       SecurityProperties security, AuditService audit, Clock clock) {
        this.users = users;
        this.orgService = orgService;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.rateLimiter = rateLimiter;
        this.rateLimits = rateLimits;
        this.security = security;
        this.audit = audit;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("timing-equaliser-" + System.nanoTime());
    }

    /** {@code noRollbackFor}: a failed attempt must still persist the incremented failure counter. */
    @Transactional(noRollbackFor = ApiException.class)
    public Session login(String email, String password, String clientIp) {
        String normalisedEmail = email.trim().toLowerCase();
        rateLimiter.consume("login:ip:" + clientIp, rateLimits.loginsPerMinute());
        rateLimiter.consume("login:email:" + normalisedEmail, rateLimits.loginsPerMinute());

        Optional<User> found = users.findByEmailIgnoreCase(normalisedEmail);
        if (found.isEmpty()) {
            passwordEncoder.matches(password, dummyHash);
            throw ApiException.unauthorized("INVALID_CREDENTIALS", INVALID_CREDENTIALS);
        }
        User user = found.get();
        Instant now = clock.instant();
        if (user.isLocked(now)) {
            throw ApiException.locked("ACCOUNT_LOCKED", "Too many failed attempts. Try again later.");
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            user.registerFailedLogin(now, security.maxFailedLogins(), security.lockoutDuration());
            if (user.isLocked(now)) {
                audit.record(user.getId(), "ACCOUNT_LOCKED", "USER", user.getId(), "Locked after repeated failed logins");
            }
            throw ApiException.unauthorized("INVALID_CREDENTIALS", INVALID_CREDENTIALS);
        }
        user.registerSuccessfulLogin();
        return new Session(user, tokenService.issueAccessToken(user), tokenService.issueRefreshToken(user.getId()).rawValue());
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Session refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw ApiException.unauthorized("INVALID_REFRESH_TOKEN", "Session expired, please log in again");
        }
        TokenService.IssuedRefreshToken rotated = tokenService.rotate(refreshToken);
        User user = orgService.getUser(rotated.userId());
        return new Session(user, tokenService.issueAccessToken(user), rotated.rawValue());
    }

    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            tokenService.revoke(refreshToken);
        }
    }
}
