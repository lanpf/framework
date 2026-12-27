package com.cloud.framework.ratelimiter.local;

import com.cloud.framework.kernel.validation.Require;
import com.cloud.framework.ratelimiter.RateLimiter;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;
import java.util.function.LongSupplier;

/** 锁外只读不可变的决策数据。可变存储仅由同键 compute 访问，跨键回收在 compute 之外进行。 */
abstract class AbstractLocalRateLimiter<K, S> implements RateLimiter<K> {

    static final int SMALL_CAPACITY = 64;
    private static final Duration MAX_DURATION = Duration.ofNanos(Long.MAX_VALUE);

    private final ConcurrentHashMap<K, Version<S>> states = new ConcurrentHashMap<>();
    private final Semaphore slots;
    private final int maxKeys;
    private final LongSupplier ticker;
    private final AtomicBoolean cleaning = new AtomicBoolean();
    private final long origin;
    private final AtomicLong sequence = new AtomicLong();
    private final ConcurrentSkipListMap<Deadline, K> deadlines;
    private volatile Long nextCheck;

    AbstractLocalRateLimiter(int maxKeys, LongSupplier ticker) {
        this.maxKeys = Require.positive(maxKeys, "maxKeys must be positive");
        slots = new Semaphore(maxKeys);
        this.ticker = Require.notNull(ticker, "ticker must not be null");
        deadlines = maxKeys > SMALL_CAPACITY ? new ConcurrentSkipListMap<>() : null;
        origin = ticker.getAsLong();
    }

    static long nanos(Duration duration) {
        return Require.satisfies(duration, value -> !value.isZero() && !value.isNegative()
                && value.compareTo(MAX_DURATION) <= 0, "duration must fit in a positive nanosecond count").toNanos();
    }

    @Override
    public final boolean tryAcquire(K key) {
        Require.notNull(key, "key must not be null");
        Version<S> current = states.get(key);
        if (current != null && !canAcquire(current.state, ticker.getAsLong()) && states.get(key) == current) {
            return false;
        }

        Attempt attempt = new Attempt();
        states.compute(key, attempt);
        if (attempt.full) {
            reclaim();
            states.compute(key, attempt);
        }
        return attempt.granted;
    }

    /** 快速拒绝与按键更新均调用此方法，只能读取当前版本的不可变摘要。 */
    abstract boolean canAcquire(S current, long now);

    /** 仅在同键 compute 内放行后调用，current 为空表示新键。复用可变存储时必须发布新的状态版本。 */
    abstract S acquire(S current, long now);

    /** 按不可变摘要计算恢复至初始额度所需的纳秒数，非正值表示可安全回收。续期不能提前恢复。 */
    abstract long evictionDelay(S current, long now);

    /** 在发布新版本时计算相对实例起点的无符号恢复时间偏移。 */
    long indexedDeadline(S current, long now, long elapsedSinceOrigin) {
        return elapsedSinceOrigin + evictionDelay(current, now);
    }

    private final class Attempt implements BiFunction<K, Version<S>, Version<S>> {

        private boolean full;
        private boolean granted;

        @Override
        public Version<S> apply(K key, Version<S> previous) {
            S current = previous == null ? null : previous.state;
            long now = ticker.getAsLong();
            if (current != null && !canAcquire(current, now)) {
                return previous;
            }
            if (current == null && !slots.tryAcquire()) {
                full = true;
                return null;
            }
            try {
                S next = acquire(current, now);
                Require.state(next != null, "acquire must produce a state");
                Deadline deadline = deadlines == null ? null : schedule(key, previous, next, now);
                granted = true;
                return new Version<>(next, deadline);
            } finally {
                if (current == null && !granted) {
                    slots.release();
                }
            }
        }
    }

    private Deadline schedule(K key, Version<S> previous, S next, long now) {
        long elapsed = indexedDeadline(next, now, now - origin);
        if (previous != null && previous.deadline.elapsed() == elapsed) {
            return previous.deadline;
        }
        Deadline updated = new Deadline(elapsed, sequence.getAndIncrement());
        deadlines.put(updated, key);
        if (previous != null) {
            deadlines.remove(previous.deadline);
        }
        return updated;
    }

    private void reclaim() {
        Long check = nextCheck;
        if ((check != null && ticker.getAsLong() - check < 0) || !cleaning.compareAndSet(false, true)) {
            return;
        }
        try {
            if (deadlines == null) {
                reclaimSmall();
            } else {
                reclaimEarliest();
            }
        } finally {
            cleaning.set(false);
        }
    }

    /** 小容量不为每次放行维护排序索引。仅完整观察到全部占用槽位时才缓存下次检查时间。 */
    private void reclaimSmall() {
        long start = ticker.getAsLong();
        long earliest = Long.MAX_VALUE;
        int retained = 0;
        for (Map.Entry<K, Version<S>> entry : states.entrySet()) {
            Version<S> version = entry.getValue();
            long delay = evictionDelay(version.state, ticker.getAsLong());
            if (delay <= 0) {
                if (states.remove(entry.getKey(), version)) {
                    slots.release();
                    return;
                }
            } else {
                earliest = Math.min(earliest, delay);
                retained++;
            }
        }
        nextCheck = retained == maxKeys ? start + earliest : null;
    }

    private void reclaimEarliest() {
        Map.Entry<Deadline, K> candidate = deadlines.firstEntry();
        if (candidate == null) {
            return;
        }
        Deadline deadline = candidate.getKey();
        K key = candidate.getValue();
        Version<S> version = states.get(key);
        if (version == null || version.deadline != deadline) {
            // 初次发布或续期与读取索引交错，不能根据旧索引淘汰新状态。
            return;
        }
        long now = ticker.getAsLong();
        if (Long.compareUnsigned(now - origin, deadline.elapsed()) >= 0
                && evictionDelay(version.state, now) <= 0 && states.remove(key, version)) {
            deadlines.remove(deadline);
            slots.release();
        }
    }

    /** 每次成功申请均产生独立身份，即使两个时间点与计数值完全相同。 */
    private static final class Version<S> {
        private final S state;
        private final Deadline deadline;

        private Version(S state, Deadline deadline) {
            this.state = state;
            this.deadline = deadline;
        }
    }

    /** 相对起点排序，允许经过 nanoTime 符号边界和长周期相加后的有符号溢出。 */
    private record Deadline(long elapsed, long sequence) implements Comparable<Deadline> {
        @Override
        public int compareTo(Deadline other) {
            int order = Long.compareUnsigned(elapsed, other.elapsed);
            return order == 0 ? Long.compare(sequence, other.sequence) : order;
        }
    }
}
