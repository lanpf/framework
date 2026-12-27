import com.cloud.framework.ratelimiter.RateLimiter;
import com.cloud.framework.ratelimiter.counter.IntervalCounter;
import com.cloud.framework.ratelimiter.local.FixedWindowRateLimiter;
import com.cloud.framework.ratelimiter.local.IntervalRateLimiter;
import com.cloud.framework.ratelimiter.local.SlidingWindowRateLimiter;
import com.cloud.framework.ratelimiter.local.TokenBucketRateLimiter;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    public Boolean call() {
        Duration period = Duration.ofDays(1);
        List<RateLimiter<String>> limiters = List.of(
                new IntervalRateLimiter<>(period, 2),
                new FixedWindowRateLimiter<>(1, period, 2),
                new SlidingWindowRateLimiter<>(1, period, 2),
                new TokenBucketRateLimiter<>(1, 1, period, 2));
        RateLimiter<String> daily = new TokenBucketRateLimiter<>(200_000, 200_000, period, 1);
        IntervalCounter counter = new IntervalCounter(period);
        IntervalCounter.Summary first = counter.record(3).orElseThrow();
        return first.count() == 3 && !first.elapsed().isNegative() && counter.record().isEmpty()
                && daily.tryAcquire("a") && daily.tryAcquire("a") && !daily.tryAcquire("b")
                && limiters.stream().allMatch(limiter -> limiter.tryAcquire("a")
                && !limiter.tryAcquire("a") && limiter.tryAcquire("b") && !limiter.tryAcquire("c"));
    }
}
