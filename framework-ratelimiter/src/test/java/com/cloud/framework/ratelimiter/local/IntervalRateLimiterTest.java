package com.cloud.framework.ratelimiter.local;

import com.cloud.framework.kernel.error.FrameworkException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IntervalRateLimiterTest {

    private final AtomicLong now = new AtomicLong();

    @Test
    void shouldKeepOriginalDeadlineAcrossRejectionsAndNanoTimeWrap() {
        now.set(Long.MAX_VALUE - 5);
        var limiter = new IntervalRateLimiter<String>(Duration.ofNanos(10), 1, now::get);
        assertThat(limiter.tryAcquire("a")).isTrue();
        now.addAndGet(9);
        assertThat(limiter.tryAcquire("a")).isFalse();
        assertThat(limiter.tryAcquire("b")).isFalse();
        now.incrementAndGet();
        assertThat(limiter.tryAcquire("a")).isTrue();
        assertThat(limiter.tryAcquire("b")).isFalse();
        now.addAndGet(10);
        assertThat(limiter.tryAcquire("b")).isTrue();
    }

    @Test
    void shouldRejectInvalidParameters() {
        for (Duration invalid : new Duration[]{null, Duration.ZERO, Duration.ofNanos(-1), Duration.ofSeconds(Long.MAX_VALUE)}) {
            assertThatThrownBy(() -> new IntervalRateLimiter<>(invalid, 1)).isInstanceOf(FrameworkException.class);
        }
        assertThatThrownBy(() -> new IntervalRateLimiter<>(Duration.ofSeconds(1), 0))
                .isInstanceOf(FrameworkException.class);
    }
}
