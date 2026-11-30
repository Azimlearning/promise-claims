package com.promise.core.auth;

import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;

/** The signed-in person, read only from the verified token. */
public record CurrentUser(UUID id, Role role, String market) {

    public static CurrentUser from(Jwt jwt) {
        return new CurrentUser(UUID.fromString(jwt.getSubject()),
                Role.valueOf(jwt.getClaimAsString("role")), jwt.getClaimAsString("market"));
    }

    public boolean isClaimant() {
        return role == Role.CLAIMANT;
    }
}
