package com.hybridtrack.common.security;

import com.hybridtrack.org.Role;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * The authenticated caller, built from the validated JWT. Controllers receive it as a method
 * parameter (see {@link CurrentUserArgumentResolver}); it is never taken from request input.
 */
public record CurrentUser(UUID id, String email, String name, Role role) {

    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_NAME = "name";
    public static final String CLAIM_EMAIL = "email";

    public static CurrentUser from(Jwt jwt) {
        return new CurrentUser(
                UUID.fromString(jwt.getSubject()),
                jwt.getClaimAsString(CLAIM_EMAIL),
                jwt.getClaimAsString(CLAIM_NAME),
                Role.valueOf(jwt.getClaimAsString(CLAIM_ROLE)));
    }

    public boolean is(Role other) {
        return role == other;
    }
}
