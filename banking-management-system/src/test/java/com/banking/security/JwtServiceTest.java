package com.banking.security;

import com.banking.security.jwt.JwtService;
import com.banking.testsupport.TestData;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "unit-test-only-secret-that-is-at-least-32-chars";

    @Test
    void generatedTokenIsValidForTheSameUser() {
        JwtService jwtService = new JwtService(SECRET, 60_000L);
        CustomUserDetails user = TestData.customerCaller(1L, 10L);

        String token = jwtService.generateToken(user);

        assertThat(jwtService.extractUsername(token)).isEqualTo("user1@test.com");
        assertThat(jwtService.isTokenValid(token, user)).isTrue();
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtService jwtService = new JwtService(SECRET, 60_000L);
        String token = jwtService.generateToken(TestData.customerCaller(1L, 10L));
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThatThrownBy(() -> jwtService.extractUsername(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService jwtService = new JwtService(SECRET, -1_000L);
        String token = jwtService.generateToken(TestData.customerCaller(1L, 10L));

        assertThatThrownBy(() -> jwtService.extractUsername(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecretIsRefused() {
        assertThatThrownBy(() -> new JwtService("too-short", 60_000L)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtService("", 60_000L)).isInstanceOf(IllegalStateException.class);
    }
}
