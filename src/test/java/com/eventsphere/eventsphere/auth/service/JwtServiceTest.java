package com.eventsphere.eventsphere.auth.service;

import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String VALID_BASE64_SECRET = Base64.getEncoder()
            .encodeToString("0123456789abcdef0123456789abcdef".getBytes());

    @Test
    void generatesAndValidatesAccessTokenClaims() {
        JwtService jwtService = new JwtService(propsWithSecret(VALID_BASE64_SECRET));
        UUID userId = UUID.randomUUID();

        User user = new User();
        user.setId(userId);
        user.setEmail("attendee@eventsphere.test");
        user.setRole(UserRole.ATTENDEE);

        String token = jwtService.generateAccessToken(user);
        JwtService.JwtClaims claims = jwtService.parseAndValidate(token);

        assertThat(claims.userId()).isEqualTo(userId);
        assertThat(claims.email()).isEqualTo("attendee@eventsphere.test");
        assertThat(claims.role()).isEqualTo(UserRole.ATTENDEE);
    }

    @Test
    void rejectsTamperedToken() {
        JwtService jwtService = new JwtService(propsWithSecret(VALID_BASE64_SECRET));
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("user@eventsphere.test");
        user.setRole(UserRole.ORGANIZER);

        String token = jwtService.generateAccessToken(user);
        String tampered = token.substring(0, token.length() - 4) + "xxxx";

        assertThatThrownBy(() -> jwtService.parseAndValidate(tampered))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsShortSecret() {
        String shortSecret = Base64.getEncoder().encodeToString("too-short".getBytes());
        JwtService jwtService = new JwtService(propsWithSecret(shortSecret));

        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("user@eventsphere.test");
        user.setRole(UserRole.ATTENDEE);

        assertThatThrownBy(() -> jwtService.generateAccessToken(user))
                .isInstanceOf(IllegalStateException.class);
    }

    private AppProperties propsWithSecret(String secret) {
        AppProperties props = new AppProperties();
        props.getSecurity().getJwt().setSecret(secret);
        props.getSecurity().getJwt().setIssuer("eventsphere");
        props.getSecurity().getJwt().setAccessExpirationSeconds(900);
        return props;
    }
}
