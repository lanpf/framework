package com.cloud.framework.ratelimiter.local;

import com.cloud.framework.ratelimiter.RateLimiter;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimiterBoundaryTest {

    private static final Duration WINDOW = Duration.ofNanos(10);
    private final AtomicLong now = new AtomicLong();

    @Test
    void shouldPreserveDeadlinesAcrossSignedNanoTimeWrap() {
        now.set(Long.MAX_VALUE - 5);
        List<RateLimiter<Integer>> limiters = List.of(
                new FixedWindowRateLimiter<>(1, WINDOW, 1, now::get),
                new SlidingWindowRateLimiter<>(1, WINDOW, 1, now::get),
                new TokenBucketRateLimiter<>(1, 1, WINDOW, 1, now::get));
        for (RateLimiter<Integer> limiter : limiters) {
            assertThat(limiter.tryAcquire(1)).isTrue();
            assertThat(limiter.tryAcquire(2)).isFalse();
        }
        now.addAndGet(9);
        for (RateLimiter<Integer> limiter : limiters) {
            assertThat(limiter.tryAcquire(1)).isFalse();
            assertThat(limiter.tryAcquire(2)).isFalse();
        }
        now.incrementAndGet();
        for (RateLimiter<Integer> limiter : limiters) {
            assertThat(limiter.tryAcquire(2)).isTrue();
            assertThat(limiter.tryAcquire(1)).isFalse();
        }
    }

    @Test
    void shouldRecoverOneSlotAtATimeUnderSustainedCapacityPressure() {
        int keys = 64;
        Duration interval = Duration.ofMinutes(1);
        long step = interval.toNanos() / keys;
        var limiter = new IntervalRateLimiter<Integer>(interval, keys, now::get);
        for (int key = 0; key < keys; key++) {
            now.set(step * key);
            assertThat(limiter.tryAcquire(key)).isTrue();
        }
        for (int key = keys; key < keys * 4; key++) {
            now.set(step * key - 1);
            assertThat(limiter.tryAcquire(key)).isFalse();
            now.incrementAndGet();
            assertThat(limiter.tryAcquire(key)).isTrue();
            assertThat(limiter.tryAcquire(key - keys)).isFalse();
            assertThat(limiter.tryAcquire(key + 1)).isFalse();
        }
    }

    @Test
    void shouldRetainExactQuotaForLargeSlidingWindowsAfterPartialExpiry() {
        int permits = 4096;
        var limiter = new SlidingWindowRateLimiter<Integer>(permits, WINDOW, 1, now::get);
        for (int i = 0; i < permits; i++) {
            now.set(i < permits / 2 ? 0 : 1);
            assertThat(limiter.tryAcquire(1)).isTrue();
        }
        assertThat(limiter.tryAcquire(1)).isFalse();
        now.set(10);
        for (int i = 0; i < permits / 2; i++) {
            assertThat(limiter.tryAcquire(1)).isTrue();
        }
        assertThat(limiter.tryAcquire(1)).isFalse();
        assertThat(limiter.tryAcquire(2)).isFalse();
    }

    @Test
    void shouldMatchIndependentModelsForBurstsAndIdlePeriods() {
        var random = new Random(334);
        var interval = new IntervalRateLimiter<Integer>(WINDOW, 1, now::get);
        var fixed = new FixedWindowRateLimiter<Integer>(3, WINDOW, 1, now::get);
        var sliding = new SlidingWindowRateLimiter<Integer>(3, WINDOW, 1, now::get);
        var bucket = new TokenBucketRateLimiter<Integer>(3, 3, WINDOW, 1, now::get);
        long nextPermit = 0;
        long boundary = 10;
        int remaining = 3;
        var accepted = new ArrayDeque<Long>();
        BigDecimal capacity = BigDecimal.valueOf(3);
        BigDecimal balance = capacity;
        for (int i = 0; i < 5000; i++) {
            int elapsed = i % 31 == 0 ? random.nextInt(50) : random.nextInt(4);
            long time = now.addAndGet(elapsed);
            boolean allowed = time >= nextPermit;
            assertThat(interval.tryAcquire(1)).as("interval step %d", i).isEqualTo(allowed);
            if (allowed) {
                nextPermit = time + 10;
            }

            while (boundary <= time) {
                boundary += 10;
                remaining = 3;
            }
            assertThat(fixed.tryAcquire(1)).as("fixed step %d", i).isEqualTo(remaining > 0);
            if (remaining > 0) {
                remaining--;
            }

            while (!accepted.isEmpty() && accepted.getFirst() <= time - 10) {
                accepted.removeFirst();
            }
            assertThat(sliding.tryAcquire(1)).as("sliding step %d", i).isEqualTo(accepted.size() < 3);
            if (accepted.size() < 3) {
                accepted.addLast(time);
            }

            balance = balance.add(BigDecimal.valueOf(elapsed * 3L, 1)).min(capacity);
            boolean hasToken = balance.compareTo(BigDecimal.ONE) >= 0;
            assertThat(bucket.tryAcquire(1)).as("bucket step %d", i).isEqualTo(hasToken);
            if (hasToken) {
                balance = balance.subtract(BigDecimal.ONE);
            }
        }
    }
}
