package com.cloud.framework.ratelimiter.local;

import com.cloud.framework.kernel.error.FrameworkException;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.time.Duration;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TokenBucketRateLimiterTest {

    private final AtomicLong now = new AtomicLong();

    @Test
    void shouldPreserveFractionalRefillThroughSuccessAndRejection() {
        var limiter = new TokenBucketRateLimiter<Integer>(2, 3, Duration.ofNanos(10), 1, now::get);
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isTrue();
        for (int time = 1; time <= 10; time++) {
            now.set(time);
            assertThat(limiter.tryAcquire(1)).as("time %d", time).isEqualTo(time == 4 || time == 7 || time == 10);
        }
        now.set(16);
        assertThat(limiter.tryAcquire(2)).isFalse();
        now.set(17);
        assertThat(limiter.tryAcquire(2)).isTrue();
    }

    @Test
    void shouldSaturateBeforeMultiplyingLargeElapsedTimes() {
        var limiter = new TokenBucketRateLimiter<Integer>(2, Integer.MAX_VALUE,
                Duration.ofNanos(Long.MAX_VALUE / 2), 1, now::get);
        assertThat(limiter.tryAcquire(1)).isTrue();
        now.set(Long.MAX_VALUE);
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isFalse();
    }

    @Test
    void shouldRefillLargeDailyQuotaAtExactBoundary() {
        var limiter = new TokenBucketRateLimiter<Integer>(200_000, 200_000, Duration.ofDays(1), 1, now::get);
        assertThat(IntStream.range(0, 200_000).allMatch(i -> limiter.tryAcquire(1))).isTrue();
        now.set(431_999_999);
        assertThat(limiter.tryAcquire(1)).isFalse();
        now.incrementAndGet();
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isFalse();
    }

    @Test
    void shouldAcceptMaximumParametersWithoutAllocatingByCapacity() {
        var limiter = new TokenBucketRateLimiter<Integer>(Integer.MAX_VALUE, Integer.MAX_VALUE,
                Duration.ofNanos(Long.MAX_VALUE), Integer.MAX_VALUE, now::get);
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isTrue();
        now.set(Long.MAX_VALUE);
        assertThat(limiter.tryAcquire(1)).isTrue();
    }

    @Test
    void shouldMatchUnscaledIntegerBalanceAcrossTickerWrap() {
        long period = 5_000_000_000_000_000_001L;
        now.set(Long.MAX_VALUE - 1000);
        var limiter = new TokenBucketRateLimiter<Integer>(7, Integer.MAX_VALUE, Duration.ofNanos(period), 1, now::get);
        var random = new Random(334);
        BigInteger cost = BigInteger.valueOf(period);
        BigInteger full = cost.multiply(BigInteger.valueOf(7));
        BigInteger balance = full;
        for (int i = 0; i < 5000; i++) {
            long elapsed = i % 4 == 0 ? random.nextLong(6_000_000_000L) : 0;
            now.addAndGet(elapsed);
            balance = balance.add(BigInteger.valueOf(elapsed).multiply(BigInteger.valueOf(Integer.MAX_VALUE))).min(full);
            boolean granted = balance.compareTo(cost) >= 0;
            assertThat(limiter.tryAcquire(1)).as("step %d", i).isEqualTo(granted);
            if (granted) {
                balance = balance.subtract(cost);
            }
        }
    }

    @Test
    void shouldReclaimExactlyAtFullRecoveryWithWideNumerator() {
        for (int keys : new int[]{1, 65}) {
            now.set(0);
            var limiter = new TokenBucketRateLimiter<Integer>(3, 3, Duration.ofNanos(Long.MAX_VALUE), keys, now::get);
            for (int key = 0; key < keys; key++) {
                for (int token = 0; token < 3; token++) {
                    assertThat(limiter.tryAcquire(key)).isTrue();
                }
            }
            now.set(Long.MAX_VALUE - 1);
            assertThat(limiter.tryAcquire(keys)).isFalse();
            now.incrementAndGet();
            assertThat(limiter.tryAcquire(keys)).isTrue();
        }
    }

    @Test
    void shouldRetainPartiallyRecoveredBucketWithoutBlockingDueKeys() {
        for (int keys : new int[]{1, 65}) {
            now.set(0);
            var limiter = new TokenBucketRateLimiter<Integer>(2, 1, Duration.ofNanos(Long.MAX_VALUE), keys, now::get);
            assertThat(limiter.tryAcquire(0)).isTrue();
            for (int key = 0; key < keys; key++) {
                assertThat(limiter.tryAcquire(key)).isTrue();
            }
            now.set(Long.MAX_VALUE - 1);
            assertThat(limiter.tryAcquire(keys)).isFalse();
            now.incrementAndGet();
            assertThat(limiter.tryAcquire(keys)).isEqualTo(keys > 1);
            assertThat(limiter.tryAcquire(0)).isTrue();
            assertThat(limiter.tryAcquire(0)).isFalse();
        }
    }

    @Test
    void shouldRejectInvalidArguments() {
        assertThatThrownBy(() -> new TokenBucketRateLimiter<>(0, 1, Duration.ofSeconds(1), 1))
                .isInstanceOf(FrameworkException.class);
        assertThatThrownBy(() -> new TokenBucketRateLimiter<>(1, 0, Duration.ofSeconds(1), 1))
                .isInstanceOf(FrameworkException.class);
        assertThatThrownBy(() -> new TokenBucketRateLimiter<>(2, 1, Duration.ofSeconds(Long.MAX_VALUE), 1))
                .isInstanceOf(FrameworkException.class);
    }
}
