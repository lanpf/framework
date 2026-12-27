package com.cloud.framework.ratelimiter.local;

import com.cloud.framework.ratelimiter.RateLimiter;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class IndexedCapacityTest {

    private final AtomicLong now = new AtomicLong();

    @Test
    void shouldReclaimOneDueKeyWithoutReadingEveryClockAtCapacity() {
        int keys = 4096;
        var reads = new AtomicInteger();
        var limiter = new IntervalRateLimiter<Integer>(Duration.ofNanos(keys), keys, () -> {
            reads.incrementAndGet();
            return now.get();
        });
        for (int i = 0; i < keys; i++) {
            now.set(i);
            assertThat(limiter.tryAcquire(i)).isTrue();
        }
        for (int i = keys; i < keys * 2; i++) {
            now.set(i);
            reads.set(0);
            assertThat(limiter.tryAcquire(i)).isTrue();
            assertThat(limiter.tryAcquire(i - keys)).isFalse();
            assertThat(reads.get()).isLessThan(16);
        }
    }

    @Test
    void shouldKeepRenewedKeysAndReclaimTheRestOfAnEqualDeadlineGroup() {
        for (int capacity : new int[]{64, 65}) {
            Duration window = Duration.ofNanos(10);
            List<RateLimiter<Integer>> limiters = List.of(
                    new IntervalRateLimiter<>(window, capacity, now::get),
                    new FixedWindowRateLimiter<>(1, window, capacity, now::get),
                    new SlidingWindowRateLimiter<>(1, window, capacity, now::get),
                    new TokenBucketRateLimiter<>(1, 1, window, capacity, now::get));
            for (RateLimiter<Integer> limiter : limiters) {
                for (int i = 0; i < capacity; i++) {
                    assertThat(limiter.tryAcquire(i)).isTrue();
                }
                assertThat(limiter.tryAcquire(capacity)).isFalse();
                now.addAndGet(10);
                assertThat(limiter.tryAcquire(0)).isTrue();
                for (int i = 1; i < capacity; i++) {
                    assertThat(limiter.tryAcquire(i + capacity)).isTrue();
                }
                assertThat(limiter.tryAcquire(0)).isFalse();
                assertThat(limiter.tryAcquire(capacity)).isFalse();
            }
        }
    }

    @Test
    void shouldReschedulePartialWindowsAndRefillsAcrossNanoTimeWrap() {
        now.set(Long.MAX_VALUE - 5);
        Duration window = Duration.ofNanos(10);
        List<RateLimiter<Integer>> limiters = List.of(
                new SlidingWindowRateLimiter<>(2, window, 65, now::get),
                new TokenBucketRateLimiter<>(2, 1, window, 65, now::get));
        for (RateLimiter<Integer> limiter : limiters) {
            for (int i = 0; i < 65; i++) {
                assertThat(limiter.tryAcquire(i)).isTrue();
            }
            now.addAndGet(6);
            assertThat(limiter.tryAcquire(0)).isTrue();
            now.addAndGet(4);
            for (int i = 1; i < 65; i++) {
                assertThat(limiter.tryAcquire(65 + i)).isTrue();
            }
            assertThat(limiter.tryAcquire(65)).isFalse();
            now.addAndGet(6);
            assertThat(limiter.tryAcquire(65)).isEqualTo(limiter instanceof SlidingWindowRateLimiter<?>);
            now.addAndGet(4);
            assertThat(limiter.tryAcquire(200)).isTrue();
        }
    }

    @Test
    void shouldSortDeadlinesBeyondSignedLongRangeWithoutEarlyEviction() {
        var limiter = new IntervalRateLimiter<Integer>(Duration.ofNanos(Long.MAX_VALUE), 65, now::get);
        assertThat(limiter.tryAcquire(0)).isTrue();
        now.incrementAndGet();
        for (int i = 1; i < 65; i++) {
            assertThat(limiter.tryAcquire(i)).isTrue();
        }
        now.set(Long.MAX_VALUE);
        assertThat(limiter.tryAcquire(65)).isTrue();
        assertThat(limiter.tryAcquire(66)).isFalse();
    }
}
