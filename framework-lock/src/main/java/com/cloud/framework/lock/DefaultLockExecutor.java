package com.cloud.framework.lock;

import com.cloud.framework.kernel.validation.Require;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Lock;

public class DefaultLockExecutor implements LockExecutor {

    private final LockProvider lockProvider;

    public DefaultLockExecutor(LockProvider lockProvider) {
        this.lockProvider = Require.notNull(lockProvider, "lockProvider must not be null");
    }

    @Override
    public <T> Optional<T> execute(LockContext context, Callable<T> callable) throws Exception {
        Require.notNull(context, "context must not be null");
        Require.notNull(callable, "callable must not be null");
        Lock lock = lockProvider.obtain(context.lockNames());
        Require.state(lock != null, "lockProvider must return a lock");
        if (!tryLock(lock, context.waitTime())) {
            return Optional.empty();
        }

        try (LockRelease ignored = lock::unlock) {
            T result = callable.call();
            Require.state(result != null, "callable must not return null");
            return Optional.of(result);
        }
    }

    private boolean tryLock(Lock lock, Duration waitTime) throws InterruptedException {
        if (waitTime.isZero()) {
            return lock.tryLock();
        }
        return lock.tryLock(waitTime.toNanos(), TimeUnit.NANOSECONDS);
    }

    @FunctionalInterface
    private interface LockRelease extends AutoCloseable {
        @Override
        void close();
    }
}
