package com.cloud.framework.ratelimiter.local;

import com.cloud.framework.kernel.validation.Require;

import java.math.BigInteger;
import java.time.Duration;
import java.util.function.LongSupplier;

/**
 * 初始满桶，按每 refillPeriod 补充 refillTokens 个的速率连续恢复，最多保留 capacity 个。
 * 容量和补充数量均为正 int，周期为可表示为正 long 纳秒数的 Duration。
 */
public final class TokenBucketRateLimiter<K> extends AbstractLocalRateLimiter<K, TokenBucketRateLimiter.Bucket> {

    private static final BigInteger MAX_NANOS = BigInteger.valueOf(Long.MAX_VALUE);
    private static final BigInteger MAX_INDEX_OFFSET = BigInteger.ONE.shiftLeft(Long.SIZE).subtract(BigInteger.ONE);

    private final int capacity;
    private final long unitsPerToken;
    private final long unitsPerNano;

    public TokenBucketRateLimiter(int capacity, int refillTokens, Duration refillPeriod, int maxKeys) {
        this(capacity, refillTokens, refillPeriod, maxKeys, System::nanoTime);
    }

    TokenBucketRateLimiter(int capacity, int refillTokens, Duration refillPeriod, int maxKeys, LongSupplier ticker) {
        super(maxKeys, ticker);
        this.capacity = Require.positive(capacity, "capacity must be positive");
        Require.positive(refillTokens, "refillTokens must be positive");
        long periodNanos = nanos(refillPeriod);
        long divisor = gcd(periodNanos, refillTokens);
        unitsPerToken = periodNanos / divisor;
        unitsPerNano = refillTokens / divisor;
    }

    private static long gcd(long a, long b) {
        while (b != 0) {
            long remainder = a % b;
            a = b;
            b = remainder;
        }
        return a;
    }

    @Override
    boolean canAcquire(Bucket current, long now) {
        return current.tokens() > 0
                || now - current.updatedAt() >= ceilNanos(unitsPerToken - current.remainder());
    }

    @Override
    Bucket acquire(Bucket current, long now) {
        if (current == null) {
            return new Bucket(capacity - 1, 0, now);
        }
        long elapsed = now - current.updatedAt();
        int missing = capacity - current.tokens();
        if (elapsed <= (Long.MAX_VALUE - current.remainder()) / unitsPerNano) {
            long units = elapsed * unitsPerNano + current.remainder();
            long added = units / unitsPerToken;
            if (added >= missing) {
                return new Bucket(capacity - 1, 0, now);
            }
            return new Bucket(current.tokens() + (int) added - 1, units % unitsPerToken, now);
        }

        // 增量超出 long 时，若所缺的全部单位仍能放入 long，则必然已满。
        if (missingUnitsFit(missing)) {
            return new Bucket(capacity - 1, 0, now);
        }
        BigInteger units = BigInteger.valueOf(elapsed).multiply(BigInteger.valueOf(unitsPerNano))
                .add(BigInteger.valueOf(current.remainder()));
        BigInteger[] parts = units.divideAndRemainder(BigInteger.valueOf(unitsPerToken));
        if (parts[0].compareTo(BigInteger.valueOf(missing)) >= 0) {
            return new Bucket(capacity - 1, 0, now);
        }
        return new Bucket(current.tokens() + parts[0].intValueExact() - 1, parts[1].longValueExact(), now);
    }

    @Override
    long evictionDelay(Bucket current, long now) {
        int missing = capacity - current.tokens();
        long elapsed = now - current.updatedAt();
        if (missingUnitsFit(missing)) {
            return ceilNanos(missing * unitsPerToken - current.remainder()) - elapsed;
        }
        // 仅截断下次检查的等待时间，不能先截断满桶时间再减去已过时间。
        return wideRefillNanos(current).subtract(BigInteger.valueOf(elapsed)).min(MAX_NANOS).longValueExact();
    }

    @Override
    long indexedDeadline(Bucket current, long now, long elapsedSinceOrigin) {
        if (missingUnitsFit(capacity - current.tokens())) {
            return super.indexedDeadline(current, now, elapsedSinceOrigin);
        }
        // 超出可观测时间范围的桶排在所有可到期键之后，不能与恰在 Long.MAX_VALUE 到期的键并列。
        BigInteger deadline = wideRefillNanos(current).add(BigInteger.valueOf(elapsedSinceOrigin));
        return deadline.min(MAX_INDEX_OFFSET).longValue();
    }

    private boolean missingUnitsFit(int missing) {
        return missing <= Long.MAX_VALUE / unitsPerToken;
    }

    private long ceilNanos(long positiveUnits) {
        return (positiveUnits - 1) / unitsPerNano + 1;
    }

    private BigInteger wideRefillNanos(Bucket current) {
        return BigInteger.valueOf(capacity - current.tokens()).multiply(BigInteger.valueOf(unitsPerToken))
                .subtract(BigInteger.valueOf(current.remainder()))
                .subtract(BigInteger.ONE).divide(BigInteger.valueOf(unitsPerNano)).add(BigInteger.ONE);
    }

    /** tokens 为扣除本次许可后的完整令牌，remainder 在 [0, unitsPerToken) 内。 */
    record Bucket(int tokens, long remainder, long updatedAt) {
    }
}
