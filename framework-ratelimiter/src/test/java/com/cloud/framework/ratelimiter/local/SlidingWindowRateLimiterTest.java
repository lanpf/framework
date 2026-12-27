package com.cloud.framework.ratelimiter.local;

import com.cloud.framework.kernel.error.FrameworkException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SlidingWindowRateLimiterTest {

    private final AtomicLong now = new AtomicLong();

    @Test
    void shouldRetainOnlyTheNewestPermitAfterLargePartialExpiry() {
        int quota = 200_000;
        var limiter = new SlidingWindowRateLimiter<Integer>(quota, Duration.ofNanos(10), 1, now::get);
        for (int i = 1; i < quota; i++) {
            assertThat(limiter.tryAcquire(1)).isTrue();
        }
        now.set(1);
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isFalse();
        now.set(10);
        assertThat(limiter.tryAcquire(2)).isFalse();
        for (int i = 1; i < quota; i++) {
            assertThat(limiter.tryAcquire(1)).isTrue();
        }
        assertThat(limiter.tryAcquire(1)).isFalse();
        now.set(11);
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isFalse();
        now.set(21);
        assertThat(limiter.tryAcquire(2)).isTrue();
    }

    @Test
    void shouldExpireOnlyTimestampsOutsideTheOpenLeftBoundary() {
        var limiter = new SlidingWindowRateLimiter<Integer>(3, Duration.ofNanos(10), 1, now::get);
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isTrue();
        now.set(4);
        assertThat(limiter.tryAcquire(1)).isTrue();
        now.set(9);
        assertThat(limiter.tryAcquire(1)).isFalse();
        now.set(10);
        assertThat(limiter.tryAcquire(2)).isFalse();
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isFalse();
        now.set(14);
        assertThat(limiter.tryAcquire(1)).isTrue();
        now.set(23);
        assertThat(limiter.tryAcquire(2)).isFalse();
        now.set(24);
        assertThat(limiter.tryAcquire(2)).isTrue();
    }

    @Test
    void shouldPreserveOrderWhenGrowingAWrappedQueueToANonPowerOfTwoLimit() {
        var limiter = new SlidingWindowRateLimiter<Integer>(7, Duration.ofNanos(10), 1, now::get);
        // 前两项过期后，新时间绕回数组开头，再按原顺序扩容。
        for (long time : new long[]{0, 1, 4, 5, 11, 11, 11, 11, 11}) {
            now.set(time);
            assertThat(limiter.tryAcquire(1)).isTrue();
        }
        assertThat(limiter.tryAcquire(1)).isFalse();
        now.set(14);
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isFalse();
        now.set(15);
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isFalse();
        now.set(21);
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryAcquire(1)).isTrue();
        }
        assertThat(limiter.tryAcquire(1)).isFalse();
        now.set(30);
        assertThat(limiter.tryAcquire(2)).isFalse();
        now.set(31);
        assertThat(limiter.tryAcquire(2)).isTrue();
    }

    @Test
    void shouldRotateRepeatedlyAcrossNanoTimeWrapWithoutResettingTheWindow() {
        var limiter = new SlidingWindowRateLimiter<Integer>(5, Duration.ofNanos(5), 1, now::get);
        now.set(Long.MAX_VALUE - 8);
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryAcquire(1)).isTrue();
            now.incrementAndGet();
        }
        for (int i = 0; i < 1000; i++) {
            assertThat(limiter.tryAcquire(1)).isTrue();
            assertThat(limiter.tryAcquire(1)).isFalse();
            assertThat(limiter.tryAcquire(2)).isFalse();
            now.incrementAndGet();
        }
    }

    @Test
    void shouldAllocateOnDemandEvenForTheMaximumConfiguredQuota() {
        var limiter = new SlidingWindowRateLimiter<Integer>(Integer.MAX_VALUE, Duration.ofNanos(10), 1, now::get);
        for (int i = 0; i < 17; i++) {
            assertThat(limiter.tryAcquire(1)).isTrue();
        }
        now.set(10);
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(2)).isFalse();
    }

    @Test
    void shouldRejectNegativePermits() {
        assertThatThrownBy(() -> new SlidingWindowRateLimiter<>(-1, Duration.ofSeconds(1), 1))
                .isInstanceOf(FrameworkException.class);
    }
}
