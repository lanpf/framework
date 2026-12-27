package com.cloud.framework.ratelimiter.counter;

import com.cloud.framework.kernel.validation.Require;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

/**
 * 线程安全的单窗口计数器。首次记录立即返回摘要，此后由达到间隔的记录触发汇总。
 * 只有调用 record 时才轮换，不启动后台任务。每个统计维度应复用自己的实例。
 */
public final class IntervalCounter {

    // 以线程 ID 低位分散写入，相邻计数相隔 128 字节，减少共享缓存行的竞争。
    private static final int STRIPES = 16;
    private static final int STRIDE = 16;
    private static final long CLOSED = -1;
    private static final Duration MAX_INTERVAL = Duration.ofNanos(Long.MAX_VALUE);

    private final long intervalNanos;
    private final LongSupplier ticker;
    private final long createdAt;
    private final AtomicReference<Window> current = new AtomicReference<>();

    /** 间隔必须能转换为正 long 纳秒数。 */
    public IntervalCounter(Duration interval) {
        this(interval, System::nanoTime);
    }

    IntervalCounter(Duration interval, LongSupplier ticker) {
        intervalNanos = Require.satisfies(interval, value -> !value.isNegative() && !value.isZero()
                && value.compareTo(MAX_INTERVAL) <= 0, "interval must fit in a positive nanosecond count").toNanos();
        this.ticker = Require.notNull(ticker, "ticker must not be null");
        createdAt = ticker.getAsLong();
    }

    /** 记录一次，等价于 record(1)。 */
    public Optional<Summary> record() {
        return record(1);
    }

    /**
     * 累加正数，超过 long 上限时饱和。到期调用计入本次摘要，其余调用返回空。
     * 同一次轮换只有一个调用方获得摘要，输出失败不会归还次数。
     */
    public Optional<Summary> record(long count) {
        Require.satisfies(count, value -> value > 0, "count must be positive");
        while (true) {
            Window window = current.get();
            long now = ticker.getAsLong();
            if (window == null || now - window.start() >= intervalNanos) {
                if (current.compareAndSet(window, new Window(now, new AtomicLongArray(STRIPES * STRIDE)))) {
                    long pending = window == null ? 0 : window.closeAndSum();
                    long start = window == null ? createdAt : window.start();
                    return Optional.of(new Summary(add(pending, count), Duration.ofNanos(now - start)));
                }
            } else {
                // 旧窗口封存前成功的累加被轮换者领取，封存后 CAS 必然失败，重读当前窗口。
                int index = (int) (Thread.currentThread().getId() & (STRIPES - 1)) * STRIDE;
                long pending = window.pending().get(index);
                if (pending != CLOSED && window.pending().compareAndSet(index, pending, add(pending, count))) {
                    return Optional.empty();
                }
            }
        }
    }

    private static long add(long pending, long count) {
        return count > Long.MAX_VALUE - pending ? Long.MAX_VALUE : pending + count;
    }

    private record Window(long start, AtomicLongArray pending) {

        long closeAndSum() {
            long total = 0;
            for (int i = 0; i < STRIPES; i++) {
                total = add(total, pending.getAndSet(i * STRIDE, CLOSED));
            }
            return total;
        }
    }

    /** 首次 elapsed 从构造时算起，之后从上次轮换算起。count 最大为 Long.MAX_VALUE。 */
    public record Summary(long count, Duration elapsed) {}
}
