package com.eventsphere.eventsphere.auth.service;

import com.eventsphere.eventsphere.common.exception.TooManyRequestsException;
import com.eventsphere.eventsphere.config.AppProperties;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthRateLimiterTest {

    @Test
    void blocksAfterMaxAttemptsWithinWindowAndRecoversAfterWindowExpires() {
        AppProperties props = new AppProperties();
        props.getSecurity().getRateLimit().setLoginMaxRequests(2);
        props.getSecurity().getRateLimit().setLoginWindowSeconds(60);

        MutableClock clock = new MutableClock(Instant.parse("2026-12-15T00:00:00Z"));
        AuthRateLimiter limiter = new AuthRateLimiter(props, clock);

        assertThatCode(() -> limiter.checkLoginAllowed("10.0.0.1", "a@test.com")).doesNotThrowAnyException();
        assertThatCode(() -> limiter.checkLoginAllowed("10.0.0.1", "a@test.com")).doesNotThrowAnyException();
        assertThatThrownBy(() -> limiter.checkLoginAllowed("10.0.0.1", "a@test.com"))
                .isInstanceOf(TooManyRequestsException.class);

        clock.advanceSeconds(61);
        assertThatCode(() -> limiter.checkLoginAllowed("10.0.0.1", "a@test.com")).doesNotThrowAnyException();
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advanceSeconds(long seconds) {
            this.current = this.current.plusSeconds(seconds);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
