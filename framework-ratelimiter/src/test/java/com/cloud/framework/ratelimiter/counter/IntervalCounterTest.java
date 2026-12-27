package com.cloud.framework.ratelimiter.counter;

import com.cloud.framework.kernel.error.FrameworkException;
import com.cloud.framework.ratelimiter.counter.IntervalCounter.Summary;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IntervalCounterTest {

    private static final Duration INTERVAL = Duration.ofNanos(10);
    private final AtomicLong now = new AtomicLong();

    @Test
    void shouldIncludeTriggeringBatchAndMeasureFromActualRotation() {
        var counter = new IntervalCounter(INTERVAL, now::get);
        now.set(4);
        assertThat(counter.record(2)).contains(new Summary(2, Duration.ofNanos(4)));
        assertThat(counter.record()).isEmpty();
        now.set(13);
        assertThat(counter.record(7)).isEmpty();
        now.set(14);
        assertThat(counter.record(3)).contains(new Summary(11, INTERVAL));
        now.set(127);
        assertThat(counter.record()).contains(new Summary(1, Duration.ofNanos(113)));
        now.set(136);
        assertThat(counter.record()).isEmpty();
        now.set(137);
        assertThat(counter.record()).contains(new Summary(2, INTERVAL));
    }

    @Test
    void shouldRejectInvalidInputsWithoutChangingPendingCount() {
        assertThatThrownBy(() -> new IntervalCounter(null)).isInstanceOf(FrameworkException.class);
        assertThatThrownBy(() -> new IntervalCounter(Duration.ZERO)).isInstanceOf(FrameworkException.class);
        assertThatThrownBy(() -> new IntervalCounter(Duration.ofNanos(-1))).isInstanceOf(FrameworkException.class);
        assertThatThrownBy(() -> new IntervalCounter(Duration.ofSeconds(Long.MAX_VALUE)))
                .isInstanceOf(FrameworkException.class);
        var counter = new IntervalCounter(INTERVAL, now::get);
        assertThatThrownBy(() -> counter.record(0)).isInstanceOf(FrameworkException.class);
        assertThat(counter.record()).contains(new Summary(1, Duration.ZERO));
        assertThat(counter.record(3)).isEmpty();
        now.set(10);
        assertThatThrownBy(() -> counter.record(Long.MIN_VALUE)).isInstanceOf(FrameworkException.class);
        assertThat(counter.record()).contains(new Summary(4, INTERVAL));
    }

    @Test
    void shouldKeepIntegerPrecisionAndSaturateWithoutEarlyRotation() {
        var counter = new IntervalCounter(INTERVAL, now::get);
        assertThat(counter.record(Long.MAX_VALUE)).contains(new Summary(Long.MAX_VALUE, Duration.ZERO));
        long large = (1L << 53) + 1;
        assertThat(counter.record(large)).isEmpty();
        now.set(10);
        assertThat(counter.record(2)).contains(new Summary(large + 2, INTERVAL));
        assertThat(counter.record(Long.MAX_VALUE - 1)).isEmpty();
        assertThat(counter.record(2)).isEmpty();
        now.set(20);
        assertThat(counter.record()).contains(new Summary(Long.MAX_VALUE, INTERVAL));
        assertThat(counter.record(1)).isEmpty();
        now.set(30);
        assertThat(counter.record(Long.MAX_VALUE)).contains(new Summary(Long.MAX_VALUE, INTERVAL));
        now.set(40);
        assertThat(counter.record()).contains(new Summary(1, INTERVAL));
    }

    @Test
    void shouldSupportMaximumIntervalAcrossTickerWrapAndIsolateInstances() {
        Duration interval = Duration.ofNanos(Long.MAX_VALUE);
        now.set(Long.MAX_VALUE - 1);
        var counter = new IntervalCounter(interval, now::get);
        var other = new IntervalCounter(interval, now::get);
        assertThat(counter.record()).contains(new Summary(1, Duration.ZERO));
        assertThat(other.record(3)).contains(new Summary(3, Duration.ZERO));
        now.addAndGet(Long.MAX_VALUE - 1);
        assertThat(counter.record(4)).isEmpty();
        now.incrementAndGet();
        assertThat(counter.record()).contains(new Summary(5, interval));
        assertThat(other.record()).contains(new Summary(1, interval));
    }

    @Test
    void shouldRetryWhenDelayedWriterFindsItsWindowClosed() throws Exception {
        var pause = new AtomicBoolean();
        var read = new CountDownLatch(1);
        var resume = new CountDownLatch(1);
        var counter = new IntervalCounter(INTERVAL, () -> {
            long time = now.get();
            if (pause.compareAndSet(true, false)) {
                read.countDown();
                try {
                    assertThat(resume.await(5, TimeUnit.SECONDS)).isTrue();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(interrupted);
                }
            }
            return time;
        });
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            assertThat(counter.record()).isPresent();
            assertThat(counter.record(2)).isEmpty();
            pause.set(true);
            Future<Optional<Summary>> delayed = pool.submit(() -> counter.record(7));
            assertThat(read.await(5, TimeUnit.SECONDS)).isTrue();
            now.set(10);
            assertThat(counter.record(3)).contains(new Summary(5, INTERVAL));
            resume.countDown();
            assertThat(delayed.get(5, TimeUnit.SECONDS)).isEmpty();
            now.set(20);
            assertThat(counter.record()).contains(new Summary(8, INTERVAL));
        } finally {
            resume.countDown();
            pool.shutdownNow();
            assertThat(pool.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void shouldReturnOneSummaryPerBoundaryAndConserveEveryConcurrentBatch() throws Exception {
        int threads = 12;
        int rounds = 100;
        var start = new CyclicBarrier(threads);
        var counter = new IntervalCounter(INTERVAL, now::get);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        long remaining = 0;
        try {
            for (int round = 0; round < rounds; round++) {
                now.set(round * INTERVAL.toNanos());
                List<Future<Optional<Summary>>> calls = new ArrayList<>();
                for (int i = 1; i <= threads; i++) {
                    int batch = i;
                    remaining += batch;
                    calls.add(pool.submit(() -> {
                        start.await(5, TimeUnit.SECONDS);
                        return counter.record(batch);
                    }));
                }
                List<Summary> results = new ArrayList<>();
                for (Future<Optional<Summary>> call : calls) {
                    call.get(5, TimeUnit.SECONDS).ifPresent(results::add);
                }
                assertThat(results).hasSize(1);
                Summary emitted = results.get(0);
                assertThat(emitted.elapsed()).isEqualTo(round == 0 ? Duration.ZERO : INTERVAL);
                remaining -= emitted.count();
                long total = (long) threads * (threads + 1) / 2;
                assertThat(remaining).isBetween(total - threads, total - 1);
            }
            now.addAndGet(INTERVAL.toNanos());
            assertThat(counter.record()).contains(new Summary(remaining + 1, INTERVAL));
        } finally {
            pool.shutdownNow();
            assertThat(pool.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void shouldConserveCountsDuringOverlappingUpdatesAndRotations() throws Exception {
        int threads = 20;
        int iterations = 2000;
        var start = new CyclicBarrier(threads);
        var counter = new IntervalCounter(INTERVAL, now::get);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<Long>> results = new ArrayList<>();
        try {
            for (int i = 1; i <= threads; i++) {
                int batch = i;
                results.add(pool.submit(() -> {
                    start.await(5, TimeUnit.SECONDS);
                    long received = 0;
                    for (int j = 0; j < iterations; j++) {
                        now.incrementAndGet();
                        Optional<Summary> summary = counter.record(batch);
                        if (summary.isPresent()) {
                            received += summary.orElseThrow().count();
                        }
                    }
                    return received;
                }));
            }
            long total = 0;
            for (Future<Long> result : results) {
                total += result.get(10, TimeUnit.SECONDS);
            }
            now.addAndGet(INTERVAL.toNanos());
            total += counter.record().orElseThrow().count();
            assertThat(total).isEqualTo((long) iterations * threads * (threads + 1) / 2 + 1);
        } finally {
            pool.shutdownNow();
            assertThat(pool.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }
    }
}
