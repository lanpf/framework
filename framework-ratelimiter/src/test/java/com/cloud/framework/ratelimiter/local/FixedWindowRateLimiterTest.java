package com.cloud.framework.ratelimiter.local;

import com.cloud.framework.kernel.error.FrameworkException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FixedWindowRateLimiterTest {

    private final AtomicLong now = new AtomicLong();

    @Test
    void shouldAlignAllKeysToCreationTimeEvenAfterSkippedWindows() {
        now.set(-85);
        var limiter = new FixedWindowRateLimiter<Integer>(2, Duration.ofNanos(10), 2, now::get);
        now.addAndGet(9);
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isFalse();
        assertThat(limiter.tryAcquire(2)).isTrue();
        assertThat(limiter.tryAcquire(3)).isFalse();
        now.incrementAndGet();
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isFalse();
        assertThat(limiter.tryAcquire(3)).isTrue();
        now.addAndGet(100);
        assertThat(limiter.tryAcquire(1)).isTrue();
    }

    @Test
    void shouldRejectInvalidPermits() {
        assertThatThrownBy(() -> new FixedWindowRateLimiter<>(0, Duration.ofSeconds(1), 1))
                .isInstanceOf(FrameworkException.class);
    }
}
