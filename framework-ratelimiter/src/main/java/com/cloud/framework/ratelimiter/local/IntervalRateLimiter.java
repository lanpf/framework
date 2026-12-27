package com.cloud.framework.ratelimiter.local;

import com.cloud.framework.kernel.validation.Require;
import com.cloud.framework.ratelimiter.RateLimiter;

import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

/** 同一键两次成功申请至少相隔 interval，拒绝不延长间隔。 */
public final class IntervalRateLimiter<K> implements RateLimiter<K> {

    private final RateLimiter<K> delegate;

    public IntervalRateLimiter(Duration interval, int maxKeys) {
        this(interval, maxKeys, System::nanoTime);
    }

    IntervalRateLimiter(Duration interval, int maxKeys, LongSupplier ticker) {
        Require.positive(maxKeys, "maxKeys must be positive");
        Require.notNull(ticker, "ticker must not be null");
        long nanos = AbstractLocalRateLimiter.nanos(interval);
        delegate = maxKeys <= AbstractLocalRateLimiter.SMALL_CAPACITY
                ? new SnapshotLimiter<>(nanos, maxKeys, ticker)
                : new IndexedLimiter<>(nanos, maxKeys, ticker);
    }

    @Override
    public boolean tryAcquire(K key) {
        return delegate.tryAcquire(key);
    }

    /** 小容量时按放行时间排列，不进入 Map 的桶锁。仅在尝试放行时复制，CAS 失败后重新读取时间和状态。 */
    private static final class SnapshotLimiter<K> implements RateLimiter<K> {
        private final long interval;
        private final int maxKeys;
        private final LongSupplier ticker;
        private final AtomicReference<Sample[]> samples = new AtomicReference<>(new Sample[0]);

        private SnapshotLimiter(long interval, int maxKeys, LongSupplier ticker) {
            this.interval = interval;
            this.maxKeys = maxKeys;
            this.ticker = ticker;
        }

        @Override
        public boolean tryAcquire(K key) {
            Require.notNull(key, "key must not be null");
            while (true) {
                Sample[] current = samples.get();
                long now = ticker.getAsLong();
                int first = 0;
                while (first < current.length && now - current[first].time() >= interval) {
                    first++;
                }
                if (current.length - first == maxKeys || contains(current, first, key)) {
                    if (samples.get() == current) {
                        return false;
                    }
                    continue;
                }
                Sample[] next = Arrays.copyOfRange(current, first, current.length + 1);
                next[next.length - 1] = new Sample(key, now);
                if (samples.compareAndSet(current, next)) {
                    return true;
                }
            }
        }

        private boolean contains(Sample[] current, int first, K key) {
            for (int i = current.length - 1; i >= first; i--) {
                if (key.equals(current[i].key())) {
                    return true;
                }
            }
            return false;
        }

        private record Sample(Object key, long time) {
        }
    }

    private static final class IndexedLimiter<K> extends AbstractLocalRateLimiter<K, Long> {
        private final long interval;

        private IndexedLimiter(long interval, int maxKeys, LongSupplier ticker) {
            super(maxKeys, ticker);
            this.interval = interval;
        }

        @Override
        boolean canAcquire(Long current, long now) {
            return evictionDelay(current, now) <= 0;
        }

        @Override
        Long acquire(Long current, long now) {
            return now;
        }

        @Override
        long evictionDelay(Long current, long now) {
            return interval - (now - current);
        }
    }
}
