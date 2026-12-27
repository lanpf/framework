package com.cloud.framework.ratelimiter.local;

import com.cloud.framework.kernel.error.FrameworkException;
import com.cloud.framework.ratelimiter.RateLimiter;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.IntPredicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalRateLimiterContractTest {

    private static final Duration PERIOD = Duration.ofNanos(10);
    private static final int THREADS = 12;
    private final AtomicLong now = new AtomicLong();

    private List<RateLimiter<String>> limiters(int maxKeys) {
        return List.of(new IntervalRateLimiter<>(PERIOD, maxKeys, now::get),
                new FixedWindowRateLimiter<>(1, PERIOD, maxKeys, now::get),
                new SlidingWindowRateLimiter<>(1, PERIOD, maxKeys, now::get),
                new TokenBucketRateLimiter<>(1, 1, PERIOD, maxKeys, now::get));
    }

    @Test
    void shouldIsolateInstancesAndReuseOnlyRecoveredSlots() {
        for (RateLimiter<String> limiter : limiters(2)) {
            assertThatThrownBy(() -> limiter.tryAcquire(null)).isInstanceOf(FrameworkException.class);
            assertThat(limiter.tryAcquire("a")).isTrue();
            assertThat(limiter.tryAcquire(new String("a"))).isFalse();
            assertThat(limiter.tryAcquire("b")).isTrue();
            for (int i = 0; i < 1000; i++) {
                assertThat(limiter.tryAcquire("unknown" + i)).isFalse();
            }
            assertThat(limiter.tryAcquire("a")).isFalse();
            for (int i = 0; i < 100; i++) {
                now.addAndGet(10);
                assertThat(limiter.tryAcquire("a" + i)).isTrue();
                assertThat(limiter.tryAcquire("b" + i)).isTrue();
                assertThat(limiter.tryAcquire("c")).isFalse();
            }
        }
    }

    @Test
    void shouldGrantExactQuotaPerKeyUnderContention() throws Exception {
        for (RateLimiter<String> limiter : limiters(2)) {
            assertThat(race(i -> limiter.tryAcquire("same"))).isOne();
            now.addAndGet(10);
            assertThat(race(i -> limiter.tryAcquire("same"))).isOne();
            assertThat(race(i -> limiter.tryAcquire("other" + i))).isOne();
        }
        List<RateLimiter<String>> bursts = List.of(
                new FixedWindowRateLimiter<>(5, PERIOD, 1, now::get),
                new SlidingWindowRateLimiter<>(5, PERIOD, 1, now::get),
                new TokenBucketRateLimiter<>(5, 5, PERIOD, 1, now::get));
        for (RateLimiter<String> limiter : bursts) {
            for (int round = 0; round < 3; round++) {
                assertThat(race(i -> limiter.tryAcquire("same"))).isEqualTo(5);
                now.addAndGet(10);
            }
        }
    }

    @Test
    void shouldConsumeOnlyExpiredSlidingWindowSlotsUnderContention() throws Exception {
        var limiter = new SlidingWindowRateLimiter<String>(7, PERIOD, 1, now::get);
        for (int i = 0; i < 7; i++) {
            now.set(i);
            assertThat(limiter.tryAcquire("hot")).isTrue();
        }
        // 首轮只过期最早的两项。后续并发追加不断绕回，另一键始终不能回收热键。
        for (long time = 11; time <= 41; time += 10) {
            now.set(time);
            assertThat(race(i -> limiter.tryAcquire("hot"))).isEqualTo(2);
            assertThat(limiter.tryAcquire("other")).isFalse();
            now.set(time + 5);
            assertThat(race(i -> limiter.tryAcquire("hot"))).isEqualTo(5);
            assertThat(limiter.tryAcquire("other")).isFalse();
        }
        now.addAndGet(10);
        assertThat(limiter.tryAcquire("other")).isTrue();
    }

    @Test
    void shouldKeepExactlyOneSlidingWindowWhenRenewalRacesWithReclamation() throws Exception {
        int permits = 5;
        var limiter = new SlidingWindowRateLimiter<String>(permits, PERIOD, 1, now::get);
        assertThat(limiter.tryAcquire("old")).isTrue();
        for (int round = 0; round < 8; round++) {
            now.addAndGet(10);
            var owner = new AtomicReference<String>();
            int granted = race(i -> {
                String key = i % 2 == 0 ? "old" : "new";
                if (!limiter.tryAcquire(key)) {
                    return false;
                }
                owner.compareAndSet(null, key);
                assertThat(owner.get()).isEqualTo(key);
                return true;
            });
            assertThat(granted).isBetween(1, permits);
            // 清理期间允许保守拒绝，但已放行的键必须完整保留本轮计数。
            for (int i = granted; i < permits; i++) {
                assertThat(limiter.tryAcquire(owner.get())).isTrue();
            }
            assertThat(limiter.tryAcquire("old")).isFalse();
            assertThat(limiter.tryAcquire("new")).isFalse();
        }
    }

    @Test
    void shouldNeverOversubscribeOrLeakCapacityDuringConcurrentReclamation() throws Exception {
        for (RateLimiter<String> limiter : limiters(THREADS)) {
            assertThat(race(i -> limiter.tryAcquire("old" + i))).isEqualTo(THREADS);
            now.addAndGet(10);
            int admitted = race(i -> limiter.tryAcquire("new" + i));
            for (int i = 0; i < THREADS; i++) {
                if (limiter.tryAcquire("new" + i)) {
                    admitted++;
                }
            }
            assertThat(admitted).isEqualTo(THREADS);
            assertThat(limiter.tryAcquire("extra")).isFalse();
        }
    }

    @Test
    void shouldAdmitEveryDistinctKeyWhenTheEntireSmallSnapshotExpires() throws Exception {
        var limiter = new IntervalRateLimiter<Integer>(PERIOD, THREADS, now::get);
        for (int round = 0; round < 10; round++) {
            int base = round * THREADS;
            assertThat(race(i -> limiter.tryAcquire(base + i))).isEqualTo(THREADS);
            assertThat(race(i -> limiter.tryAcquire(base + i))).isZero();
            assertThat(limiter.tryAcquire(-1)).isFalse();
            now.addAndGet(10);
        }
    }

    @Test
    void shouldBoundIndexedAdmissionsAndRecoverAfterConcurrentReclamation() throws Exception {
        var limiter = new IntervalRateLimiter<Integer>(PERIOD, 65, now::get);
        for (int i = 0; i < 65; i++) {
            assertThat(limiter.tryAcquire(i)).isTrue();
        }
        // 续期时先补齐 64 个活跃键，只留下一个可回收槽位。
        now.set(10);
        for (int i = 0; i < 64; i++) {
            assertThat(limiter.tryAcquire(i)).isTrue();
        }
        assertThat(race(i -> limiter.tryAcquire(100 + i))).isOne();
        assertThat(limiter.tryAcquire(64)).isFalse();
        now.set(20);
        assertThat(limiter.tryAcquire(64)).isTrue();
    }

    @Test
    void shouldKeepCollidingKeysIndependentUnderContention() throws Exception {
        // "Aa" 和 "BB" 的 String 哈希相同。
        assertThat("Aa".hashCode()).isEqualTo("BB".hashCode());
        for (RateLimiter<String> limiter : limiters(2)) {
            assertThat(race(i -> limiter.tryAcquire(i % 2 == 0 ? "Aa" : "BB"))).isEqualTo(2);
            assertThat(limiter.tryAcquire("Aa")).isFalse();
            assertThat(limiter.tryAcquire("BB")).isFalse();
            assertThat(limiter.tryAcquire("other")).isFalse();
        }
    }

    @Test
    void shouldRecheckFastRejectionWhenTheObservedStateWasReclaimed() throws Exception {
        var pauseNextRead = new AtomicBoolean();
        var observed = new CountDownLatch(1);
        var resume = new CountDownLatch(1);
        var limiter = new IntervalRateLimiter<String>(PERIOD, 2, () -> {
            long sampled = now.get();
            if (pauseNextRead.compareAndSet(true, false)) {
                observed.countDown();
                await(resume);
            }
            return sampled;
        });
        assertThat(limiter.tryAcquire("a")).isTrue();
        assertThat(limiter.tryAcquire("b")).isTrue();
        pauseNextRead.set(true);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Boolean> pending = pool.submit(() -> limiter.tryAcquire("a"));
            await(observed);
            now.set(10);
            assertThat(limiter.tryAcquire("c")).isTrue();
            resume.countDown();
            assertThat(pending.get(10, TimeUnit.SECONDS)).isTrue();
            assertThat(limiter.tryAcquire("a")).isFalse();
            assertThat(limiter.tryAcquire("c")).isFalse();
            assertThat(limiter.tryAcquire("b")).isFalse();
        } finally {
            resume.countDown();
            pool.shutdownNow();
            assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError(interrupted);
        }
    }

    @Test
    void shouldKeepAStateRenewedWhileReclamationIsInProgress() throws Exception {
        verifyConcurrentRenewal(1);
        verifyConcurrentRenewal(65);
    }

    private void verifyConcurrentRenewal(int capacity) throws Exception {
        now.set(0);
        CountDownLatch observed = new CountDownLatch(1);
        CountDownLatch resume = new CountDownLatch(1);
        var limiter = new AbstractLocalRateLimiter<String, Long>(capacity, now::get) {
            @Override
            boolean canAcquire(Long current, long time) {
                return time - current >= 10;
            }

            @Override
            Long acquire(Long current, long time) {
                return time;
            }

            @Override
            long evictionDelay(Long current, long time) {
                if (time - current >= 10) {
                    observed.countDown();
                    await(resume);
                }
                return 10 - (time - current);
            }
        };
        assertThat(limiter.tryAcquire("a")).isTrue();
        now.set(5);
        for (int i = 1; i < capacity; i++) {
            assertThat(limiter.tryAcquire("active" + i)).isTrue();
        }
        now.set(10);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Boolean> other = pool.submit(() -> limiter.tryAcquire("b"));
            await(observed);
            // 清理线程尚未归还槽位，其余新键允许保守拒绝。
            assertThat(limiter.tryAcquire("c")).isFalse();
            assertThat(limiter.tryAcquire("a")).isTrue();
            resume.countDown();
            assertThat(other.get(10, TimeUnit.SECONDS)).isFalse();
            assertThat(limiter.tryAcquire("a")).isFalse();
            assertThat(limiter.tryAcquire("b")).isFalse();
            now.set(20);
            assertThat(limiter.tryAcquire("c")).isTrue();
        } finally {
            resume.countDown();
            pool.shutdownNow();
            assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void shouldReturnReservedSlotOnFailureAndKeepExistingState() {
        var limiter = new AbstractLocalRateLimiter<String, Integer>(1, now::get) {
            @Override
            boolean canAcquire(Integer current, long time) {
                return current < 2;
            }

            @Override
            Integer acquire(Integer current, long time) {
                if (time % 2 == 0) {
                    throw new IllegalStateException();
                }
                return current == null ? 1 : current + 1;
            }

            @Override
            long evictionDelay(Integer current, long time) {
                return 10;
            }
        };
        assertThatThrownBy(() -> limiter.tryAcquire("a")).isInstanceOf(IllegalStateException.class);
        now.set(1);
        assertThat(limiter.tryAcquire("b")).isTrue();
        now.set(2);
        assertThatThrownBy(() -> limiter.tryAcquire("b")).isInstanceOf(IllegalStateException.class);
        now.set(3);
        assertThat(limiter.tryAcquire("c")).isFalse();
        assertThat(limiter.tryAcquire("b")).isTrue();
        assertThat(limiter.tryAcquire("b")).isFalse();
    }

    @Test
    void shouldShareWideRefillRemainderAcrossConcurrentCalls() throws Exception {
        var limiter = new TokenBucketRateLimiter<String>(3, 2, Duration.ofNanos(Long.MAX_VALUE), 1, now::get);
        assertThat(race(i -> limiter.tryAcquire("same"))).isEqualTo(3);
        now.set(Long.MAX_VALUE / 2);
        assertThat(race(i -> limiter.tryAcquire("same"))).isZero();
        now.incrementAndGet();
        assertThat(race(i -> limiter.tryAcquire("same"))).isOne();
        now.set(Long.MAX_VALUE);
        assertThat(race(i -> limiter.tryAcquire("same"))).isOne();
    }

    private static int race(IntPredicate operation) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CyclicBarrier start = new CyclicBarrier(THREADS);
        try {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                int index = i;
                results.add(pool.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return operation.test(index);
                }));
            }
            int admitted = 0;
            for (Future<Boolean> result : results) {
                if (result.get(10, TimeUnit.SECONDS)) {
                    admitted++;
                }
            }
            return admitted;
        } finally {
            pool.shutdownNow();
            assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }
}
