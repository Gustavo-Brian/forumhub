package com.alura.forumhub.security;

import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Component
public class JwtTokenProvider {
    private final SecretKey key;
    private final JwtParser parser;
    private final long expirationMs;

    public JwtTokenProvider(@Value("${security.jwt.secret}") String secret,
                            @Value("${security.jwt.expiration}") long expirationMs) {
        if (secret.isBlank() || secret.startsWith("${") || expirationMs <= 0) {
            throw new IllegalArgumentException("JWT configuration is missing or invalid");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.parser = Jwts.parser().verifyWith(key).requireIssuer("forumhub").build();
        this.expirationMs = expirationMs;
    }

    public String generateToken(String subject) {
        Instant now = Instant.now();
        return Jwts.builder().issuer("forumhub").subject(subject)
                .issuedAt(Date.from(now)).expiration(Date.from(now.plusMillis(expirationMs)))
                .signWith(key, Jwts.SIG.HS256).compact();
    }

    public String getSubject(String token) {
        var signed = parser.parseSignedClaims(token);
        var claims = signed.getPayload();
        if (!"HS256".equals(signed.getHeader().getAlgorithm()) || claims.getExpiration() == null
                || claims.getSubject() == null || claims.getSubject().isBlank()) {
            throw new MalformedJwtException("Invalid access token");
        }
        return claims.getSubject();
    }
}
