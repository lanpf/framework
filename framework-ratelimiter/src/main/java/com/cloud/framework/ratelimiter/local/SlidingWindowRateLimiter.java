package com.cloud.framework.ratelimiter.local;

import com.cloud.framework.kernel.validation.Require;

import java.time.Duration;
import java.util.function.LongSupplier;

/** 精确滑动窗口，每键在 (now - window, now] 内最多放行 permits 次，同一时刻的许可分别计数。 */
public final class SlidingWindowRateLimiter<K> extends AbstractLocalRateLimiter<K, SlidingWindowRateLimiter.Window> {

    private final int permits;
    private final long windowNanos;

    public SlidingWindowRateLimiter(int permits, Duration window, int maxKeys) {
        this(permits, window, maxKeys, System::nanoTime);
    }

    SlidingWindowRateLimiter(int permits, Duration window, int maxKeys, LongSupplier ticker) {
        super(maxKeys, ticker);
        this.permits = Require.positive(permits, "permits must be positive");
        windowNanos = nanos(window);
    }

    @Override
    boolean canAcquire(Window current, long now) {
        return !current.full || now - current.oldest >= windowNanos;
    }

    @Override
    Window acquire(Window current, long now) {
        TimeQueue queue = current == null ? new TimeQueue() : current.queue;
        if (current != null && now - current.newest >= windowNanos) {
            queue.clear();
        }
        queue.append(now, windowNanos, permits);
        return new Window(queue, now, permits);
    }

    @Override
    long evictionDelay(Window current, long now) {
        return windowNanos - (now - current.newest);
    }

    /**
     * 每次放行发布新对象，条件删除按身份区分版本。锁外只读三个不可变标量，
     * 即使旧版本仍被扫描线程持有，也不会读取已被后续申请改写的队列。
     */
    static final class Window {
        private final TimeQueue queue;
        private final long oldest;
        private final long newest;
        private final boolean full;

        private Window(TimeQueue queue, long now, int permits) {
            this.queue = queue;
            oldest = queue.times[queue.head];
            newest = now;
            full = queue.size == permits;
        }
    }

    /** 仅在同一键的 compute 内访问。数组按需增长，回绕后扩容按时间顺序合并两段。 */
    private static final class TimeQueue {
        private long[] times = new long[1];
        private int head;
        private int size;

        private void clear() {
            head = 0;
            size = 0;
        }

        private void append(long now, long windowNanos, int permits) {
            while (size > 0 && now - times[head] >= windowNanos) {
                head = head + 1 == times.length ? 0 : head + 1;
                size--;
            }
            if (size == times.length) {
                grow(permits);
            }
            // 先比较尾段长度，避免大数组的 head + size 溢出。
            int suffix = times.length - head;
            int tail = size < suffix ? head + size : size - suffix;
            times[tail] = now;
            size++;
        }

        private void grow(int permits) {
            int capacity = times.length + Math.min(times.length, permits - times.length);
            long[] expanded = new long[capacity];
            int suffix = times.length - head;
            System.arraycopy(times, head, expanded, 0, suffix);
            System.arraycopy(times, 0, expanded, suffix, head);
            times = expanded;
            head = 0;
        }
    }
}
