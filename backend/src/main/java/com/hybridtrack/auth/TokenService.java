package com.hybridtrack.auth;

import com.hybridtrack.common.config.SecurityConfig;
import com.hybridtrack.common.error.ApiException;
import com.hybridtrack.common.security.CurrentUser;
import com.hybridtrack.common.security.SecurityProperties;
import com.hybridtrack.org.User;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Issues short-lived access JWTs and manages rotating, hashed refresh tokens. */
@Service
public class TokenService {

    public record AccessToken(String value, Instant expiresAt) {
    }

    /** A freshly issued refresh token: the raw value goes to the cookie and is never stored. */
    public record IssuedRefreshToken(String rawValue, UUID userId) {
    }

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JwtEncoder jwtEncoder;
    private final RefreshTokenRepository refreshTokens;
    private final SecurityProperties properties;
    private final Clock clock;

    public TokenService(JwtEncoder jwtEncoder, RefreshTokenRepository refreshTokens, SecurityProperties properties,
                        Clock clock) {
        this.jwtEncoder = jwtEncoder;
        this.refreshTokens = refreshTokens;
        this.properties = properties;
        this.clock = clock;
    }

    public AccessToken issueAccessToken(User user) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.accessTokenTtl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SecurityConfig.ISSUER)
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim(CurrentUser.CLAIM_ROLE, user.getRole().name())
                .claim(CurrentUser.CLAIM_NAME, user.getFullName())
                .claim(CurrentUser.CLAIM_EMAIL, user.getEmail())
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        return new AccessToken(token, expiresAt);
    }

    @Transactional
    public IssuedRefreshToken issueRefreshToken(UUID userId) {
        return issueInFamily(userId, UUID.randomUUID());
    }

    /**
     * Exchanges a refresh token for a new one. Presenting a token that was already rotated or revoked
     * is treated as theft: the entire family is revoked and the user must log in again.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public IssuedRefreshToken rotate(String rawToken) {
        RefreshToken current = refreshTokens.findByTokenHash(hash(rawToken))
                .orElseThrow(TokenService::invalidRefreshToken);
        if (current.isRevoked()) {
            refreshTokens.revokeFamily(current.getFamilyId());
            throw invalidRefreshToken();
        }
        if (current.isExpired(clock.instant())) {
            throw invalidRefreshToken();
        }
        current.revoke();
        return issueInFamily(current.getUserId(), current.getFamilyId());
    }

    @Transactional
    public void revoke(String rawToken) {
        refreshTokens.findByTokenHash(hash(rawToken))
                .ifPresent(token -> refreshTokens.revokeFamily(token.getFamilyId()));
    }

    private IssuedRefreshToken issueInFamily(UUID userId, UUID familyId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = clock.instant();
        refreshTokens.save(new RefreshToken(userId, hash(raw), familyId, now.plus(properties.refreshTokenTtl()), now));
        return new IssuedRefreshToken(raw, userId);
    }

    static String hash(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ApiException invalidRefreshToken() {
        return ApiException.unauthorized("INVALID_REFRESH_TOKEN", "Session expired, please log in again");
    }
}
