package com.cloud.framework.ratelimiter.local;

import com.cloud.framework.kernel.validation.Require;

import java.time.Duration;
import java.util.function.LongSupplier;

/** 以实例创建时间为共同起点，每个固定窗口内每键最多放行 permits 次。 */
public final class FixedWindowRateLimiter<K> extends AbstractLocalRateLimiter<K, FixedWindowRateLimiter.Window> {

    private final int permits;
    private final long windowNanos;
    private final long origin;

    public FixedWindowRateLimiter(int permits, Duration window, int maxKeys) {
        this(permits, window, maxKeys, System::nanoTime);
    }

    FixedWindowRateLimiter(int permits, Duration window, int maxKeys, LongSupplier ticker) {
        super(maxKeys, ticker);
        this.permits = Require.positive(permits, "permits must be positive");
        windowNanos = nanos(window);
        origin = ticker.getAsLong();
    }

    @Override
    boolean canAcquire(Window current, long now) {
        return current.count() < permits || index(now) != current.index();
    }

    @Override
    Window acquire(Window current, long now) {
        long index = index(now);
        int count = current == null || index != current.index() ? 1 : current.count() + 1;
        return new Window(index, count);
    }

    @Override
    long evictionDelay(Window current, long now) {
        return index(now) == current.index() ? windowNanos - (now - origin) % windowNanos : 0;
    }

    private long index(long now) {
        return (now - origin) / windowNanos;
    }

    record Window(long index, int count) {
    }
}
