package com.hybridtrack.auth;

import com.hybridtrack.common.security.ClientIpResolver;
import com.hybridtrack.common.security.SecurityProperties;
import com.hybridtrack.org.Role;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Access token in the response body (the SPA keeps it in memory only); refresh token in an
 * HttpOnly, SameSite=Strict cookie scoped to /api/v1/auth so JavaScript can never read it.
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication")
public class AuthController {

    static final String REFRESH_COOKIE = "ht_refresh";
    private static final String COOKIE_PATH = "/api/v1/auth";

    public record LoginRequest(@NotBlank @Email @Size(max = 255) String email,
                               @NotBlank @Size(max = 128) String password) {
    }

    public record UserSummary(UUID id, String fullName, String email, Role role) {
    }

    public record TokenResponse(String accessToken, String tokenType, long expiresIn, UserSummary user) {
    }

    private final AuthService authService;
    private final ClientIpResolver clientIpResolver;
    private final SecurityProperties security;
    private final Clock clock;

    public AuthController(AuthService authService, ClientIpResolver clientIpResolver, SecurityProperties security,
                          Clock clock) {
        this.authService = authService;
        this.clientIpResolver = clientIpResolver;
        this.security = security;
        this.clock = clock;
    }

    @PostMapping("/login")
    @Operation(summary = "Log in with email and password")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        AuthService.Session session = authService.login(request.email(), request.password(),
                clientIpResolver.resolve(http));
        return withSession(session);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate the refresh cookie and get a new access token")
    public ResponseEntity<TokenResponse> refresh(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        return withSession(authService.refresh(refreshToken));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke the refresh token family and clear the cookie")
    public ResponseEntity<Void> logout(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString())
                .build();
    }

    private ResponseEntity<TokenResponse> withSession(AuthService.Session session) {
        long expiresIn = Duration.between(clock.instant(), session.accessToken().expiresAt()).toSeconds();
        UserSummary user = new UserSummary(session.user().getId(), session.user().getFullName(),
                session.user().getEmail(), session.user().getRole());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(session.refreshToken(), security.refreshTokenTtl()).toString())
                .body(new TokenResponse(session.accessToken().value(), "Bearer", expiresIn, user));
    }

    private ResponseCookie refreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(security.refreshCookieSecure())
                .sameSite("Strict")
                .path(COOKIE_PATH)
                .maxAge(maxAge)
                .build();
    }
}
