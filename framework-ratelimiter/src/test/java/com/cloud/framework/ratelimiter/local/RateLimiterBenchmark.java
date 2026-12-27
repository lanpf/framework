package com.cloud.framework.ratelimiter.local;

import com.cloud.framework.ratelimiter.ConcurrentProbe;
import com.cloud.framework.ratelimiter.counter.CounterProbe;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static com.cloud.framework.ratelimiter.ConcurrentProbe.OPERATIONS;

public final class RateLimiterBenchmark {
    private record Key(int id, boolean collision) {
        @Override
        public int hashCode() {
            return collision ? 0 : id;
        }
    }

    public static void main(String[] args) throws Exception {
        System.out.println("scenario,threads,round,Mops,p50_ns,p99_ns,bytes_per_op,observed");
        for (int threads : new int[]{1, 8, 32}) {
            for (int round = -1; round <= 5; round++) {
                writes(threads, round, 1, false);
                writes(threads, round, 32, false);
                writes(threads, round, 32, true);
                for (int capacity : new int[]{64, 65}) {
                    capacity(threads, round, capacity, false);
                    capacity(threads, round, capacity, true);
                }
                CounterProbe.rotate(threads, round);
            }
        }
    }

    private static void writes(int threads, int round, int size, boolean collision) throws Exception {
        var keys = new Key[size];
        for (int i = 0; i < size; i++) {
            keys[i] = new Key(i, collision);
        }
        var limiter = new SlidingWindowRateLimiter<Key>(OPERATIONS / size, Duration.ofSeconds(1), size, () -> 0);
        ConcurrentProbe.run(collision ? "collision" : "sliding-" + size, threads, round,
                i -> limiter.tryAcquire(keys[i % size]) ? 1 : 0, accepted -> {
                    if (accepted != OPERATIONS || limiter.tryAcquire(keys[0])) {
                        throw new AssertionError("sliding quota mismatch");
                    }
                    return accepted;
                });
    }

    private static void capacity(int threads, int round, int size, boolean recycle) throws Exception {
        var clock = new AtomicLong();
        var limiter = new IntervalRateLimiter<Integer>(Duration.ofNanos(128), size, clock::get);
        for (int i = 0; i < size; i++) {
            if (!limiter.tryAcquire(i)) {
                throw new AssertionError("initial capacity");
            }
        }
        ConcurrentProbe.run((recycle ? "recycle-" : "reject-") + size, threads, round, i -> {
            if (recycle) {
                clock.incrementAndGet();
            }
            return limiter.tryAcquire(size + i) ? 1 : 0;
        }, accepted -> {
            if (recycle ? accepted == 0 || accepted > (long) size * (OPERATIONS / 128) : accepted != 0) {
                throw new AssertionError("admission count " + accepted);
            }
            clock.addAndGet(128);
            for (int i = 0; i <= size; i++) {
                if (limiter.tryAcquire(-1 - i) != (i < size)) {
                    throw new AssertionError("capacity after recovery");
                }
            }
            return accepted;
        });
    }
}
