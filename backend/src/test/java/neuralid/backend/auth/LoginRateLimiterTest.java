package neuralid.backend.auth;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginRateLimiterTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-08T10:00:00Z"));

    @Test
    void allowsUpToLimitPerWindowThenBlocks() {
        LoginRateLimiter limiter = new LoginRateLimiter(3, clock);
        assertTrue(limiter.tryAcquire("1.1.1.1"));
        assertTrue(limiter.tryAcquire("1.1.1.1"));
        assertTrue(limiter.tryAcquire("1.1.1.1"));
        assertFalse(limiter.tryAcquire("1.1.1.1"));
        assertTrue(limiter.tryAcquire("2.2.2.2"), "başka IP etkilenmez");
    }

    @Test
    void resetsAfterWindow() {
        LoginRateLimiter limiter = new LoginRateLimiter(1, clock);
        assertTrue(limiter.tryAcquire("ip"));
        assertFalse(limiter.tryAcquire("ip"));
        clock.advance(Duration.ofMillis(LoginRateLimiter.WINDOW_MS - 1));
        assertFalse(limiter.tryAcquire("ip"));
        clock.advance(Duration.ofMillis(1));
        assertTrue(limiter.tryAcquire("ip"));
    }

    @Test
    void rejectsNonPositiveLimit() {
        assertThrows(IllegalArgumentException.class, () -> new LoginRateLimiter(0, clock));
    }
}
