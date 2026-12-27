package com.cloud.framework.ratelimiter.counter;

import com.cloud.framework.ratelimiter.ConcurrentProbe;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

public final class CounterProbe {
    public static void rotate(int threads, int round) throws Exception {
        var clock = new AtomicLong();
        var counter = new IntervalCounter(Duration.ofNanos(128), clock::get);
        ConcurrentProbe.run("rotate", threads, round, i -> {
            clock.incrementAndGet();
            return counter.record().map(IntervalCounter.Summary::count).orElse(0L);
        }, sum -> {
            clock.addAndGet(128);
            long last = counter.record().orElseThrow().count();
            if (sum + last != ConcurrentProbe.OPERATIONS + 1L) {
                throw new AssertionError("count mismatch");
            }
            return sum;
        });
    }
}
