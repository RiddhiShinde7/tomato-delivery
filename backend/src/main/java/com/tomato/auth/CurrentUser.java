package com.tomato.auth;

import org.springframework.security.oauth2.jwt.Jwt;

/** Who is making the request, read from their access token. */
public record CurrentUser(Long id, Role role) {

    public static CurrentUser from(Jwt jwt) {
        return new CurrentUser(Long.valueOf(jwt.getSubject()), Role.valueOf(jwt.getClaimAsString("role")));
    }

    public boolean hasRole(Role expected) {
        return role == expected;
    }
}
