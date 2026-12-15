package com.eventsphere.eventsphere.auth.service;

import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Issues and verifies stateless HS256 JWT access tokens via JJWT 0.13.
 */
@Service
public class JwtService {

    private static final int MIN_SECRET_BYTES = 32;
    private final AppProperties appProperties;

    public JwtService(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    public String generateAccessToken(User user) {
        AppProperties.Jwt jwtProps = appProperties.getSecurity().getJwt();
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(jwtProps.getAccessExpirationSeconds());

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer(jwtProps.getIssuer())
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey(), Jwts.SIG.HS256)
                .compact();
    }

    public JwtClaims parseAndValidate(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey())
                .requireIssuer(appProperties.getSecurity().getJwt().getIssuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();

        UUID userId = UUID.fromString(claims.getSubject());
        String email = claims.get("email", String.class);
        String roleStr = claims.get("role", String.class);
        if (email == null || roleStr == null) {
            throw new JwtException("Missing required JWT claims");
        }
        UserRole role = UserRole.valueOf(roleStr);
        Instant expiresAt = claims.getExpiration().toInstant();
        return new JwtClaims(userId, email, role, expiresAt);
    }

    private SecretKey signingKey() {
        String encodedSecret = appProperties.getSecurity().getJwt().getSecret();
        if (encodedSecret == null || encodedSecret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET must be configured with a Base64-encoded 256-bit secret");
        }
        byte[] keyBytes = Decoders.BASE64.decode(encodedSecret.trim());
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET must decode to at least 256 bits (32 bytes)");
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public record JwtClaims(UUID userId, String email, UserRole role, Instant expiresAt) {
    }
}
