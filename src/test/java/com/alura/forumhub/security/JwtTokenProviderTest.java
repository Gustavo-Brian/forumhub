package com.alura.forumhub.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.WeakKeyException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {
    private final String secret = UUID.randomUUID().toString();
    private final JwtTokenProvider provider = new JwtTokenProvider(secret, 60_000);

    @Test
    void returnsTheAuthenticatedSubject() {
        var subject = "reader@example.test";
        assertThat(provider.getSubject(provider.generateToken(subject))).isEqualTo(subject);
    }

    @Test
    void rejectsTokensFromAnotherKey() {
        var other = new JwtTokenProvider(UUID.randomUUID().toString(), 60_000);
        var token = other.generateToken("reader@example.test");
        assertThatThrownBy(() -> provider.getSubject(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsExpiredTokensWithoutSleeping() {
        var expired = Jwts.builder().subject("reader@example.test").issuer("forumhub")
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).compact();
        assertThatThrownBy(() -> provider.getSubject(expired)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void rejectsBlankAndShortKeys() {
        assertThatThrownBy(() -> new JwtTokenProvider(" ", 1000)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new JwtTokenProvider("short", 1000)).isInstanceOf(WeakKeyException.class);
    }
}
