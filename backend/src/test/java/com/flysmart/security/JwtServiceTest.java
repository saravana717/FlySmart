package com.flysmart.security;

import com.flysmart.entity.Role;
import com.flysmart.entity.User;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String TEST_SECRET =
            "VGVzdFNlY3JldEtleUZvckZseVNtYXJ0U3ByaW5nQm9vdFRlc3RpbmdPbmx5MjU2Qml0cw==";

    private final JwtService jwtService = new JwtService(TEST_SECRET, 3_600_000L);

    @Test
    void shouldGenerateAndValidateTokenForMatchingUser() {
        UserPrincipal principal = new UserPrincipal(new User(
                "Ananya Verma",
                "ananya@flysmart.com",
                "$2a$10$encodedhash",
                "9876543210",
                Role.USER
        ));

        String token = jwtService.generateToken(principal);

        assertThat(jwtService.extractUsername(token)).isEqualTo("ananya@flysmart.com");
        assertThat(jwtService.isTokenValid(token, principal)).isTrue();
    }

    @Test
    void shouldRejectTokenForDifferentUser() {
        UserPrincipal owner = new UserPrincipal(new User(
                "Owner User",
                "owner@flysmart.com",
                "$2a$10$encodedhash",
                null,
                Role.USER
        ));
        UserPrincipal other = new UserPrincipal(new User(
                "Other User",
                "other@flysmart.com",
                "$2a$10$encodedhash",
                null,
                Role.USER
        ));

        String token = jwtService.generateToken(owner);

        assertThat(jwtService.isTokenValid(token, other)).isFalse();
    }

    @Test
    void shouldRejectTamperedOrMalformedToken() {
        UserPrincipal principal = new UserPrincipal(new User(
                "Ananya Verma",
                "ananya@flysmart.com",
                "$2a$10$encodedhash",
                null,
                Role.USER
        ));

        String token = jwtService.generateToken(principal);
        String tampered = token.substring(0, token.length() - 4) + "abcd";

        assertThat(jwtService.isTokenValid(tampered, principal)).isFalse();
        assertThat(jwtService.isTokenValid("not.a.jwt", principal)).isFalse();
    }

    @Test
    void shouldRejectExpiredToken() {
        UserPrincipal principal = new UserPrincipal(new User(
                "Ananya Verma",
                "ananya@flysmart.com",
                "$2a$10$encodedhash",
                null,
                Role.USER
        ));

        String expiredToken = Jwts.builder()
                .subject(principal.getUsername())
                .issuedAt(new Date(System.currentTimeMillis() - 120_000L))
                .expiration(new Date(System.currentTimeMillis() - 60_000L))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET)))
                .compact();

        assertThat(jwtService.isTokenValid(expiredToken, principal)).isFalse();
    }

    @Test
    void shouldRejectBlankOrShortSecret() {
        assertThatThrownBy(() -> new JwtService("  ", 3_600_000L))
                .isInstanceOf(IllegalStateException.class);

        assertThatThrownBy(() -> new JwtService("c2hvcnQ=", 3_600_000L))
                .isInstanceOf(IllegalStateException.class);
    }
}
