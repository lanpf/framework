package com.cloud.framework.lock;

import com.cloud.framework.kernel.error.FrameworkException;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.executable.ExecutableValidator;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultLockExecutorTest {

    @Test
    void shouldInheritParameterConstraintsForDirectAndDefaultMethods() throws Exception {
        DefaultLockExecutor executor = new DefaultLockExecutor(names -> new ReentrantLock());
        try (ValidatorFactory factory = Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory()) {
            ExecutableValidator validator = factory.getValidator().forExecutables();
            Method callable = DefaultLockExecutor.class.getMethod("execute", LockContext.class, Callable.class);
            Method runnable = DefaultLockExecutor.class.getMethod(
                    "execute", LockContext.class, LockExecutor.ThrowingRunnable.class);
            assertEquals(2, validator.validateParameters(executor, callable, new Object[]{null, null}).size());
            assertEquals(2, validator.validateParameters(executor, runnable, new Object[]{null, null}).size());
            Object[] valid = {new LockContext("order"), (Callable<String>) () -> "created"};
            assertEquals(0, validator.validateParameters(executor, callable, valid).size());

            LockProvider provider = names -> new ReentrantLock();
            Method obtain = LockProvider.class.getMethod("obtain", String[].class);
            Object[] keys = {new String[]{"order"}};
            assertEquals(0, validator.validateParameters(provider, obtain, keys).size());
            assertEquals(1, validator.validateParameters(provider, obtain, new Object[]{new String[0]}).size());
        }
    }

    @Test
    void shouldRejectNullResultAfterExecutionAndReleaseLock() {
        ReentrantLock lock = new ReentrantLock();
        DefaultLockExecutor executor = new DefaultLockExecutor(names -> lock);
        FrameworkException failure = assertThrows(FrameworkException.class,
                () -> executor.execute(new LockContext("order"), () -> null));

        assertEquals("100002", failure.getErrorCode());
        assertEquals("callable must not return null", failure.getMessage());
        assertFalse(lock.isLocked());
    }

    @Test
    void shouldReturnEmptyOnlyWhenTheCallableWasNotRun() throws Exception {
        DefaultLockExecutor executor = new DefaultLockExecutor(names -> new UnavailableLock());
        Callable<String> unexpected = () -> {
            throw new AssertionError("callback must not run without the lock");
        };
        assertEquals(Optional.empty(), executor.execute(new LockContext("order"), unexpected));
    }

    @Test
    void shouldPropagateInterruptedWaitWithoutRunningCallbackOrUnlocking() {
        ReentrantLock lock = new ReentrantLock();
        DefaultLockExecutor executor = new DefaultLockExecutor(names -> lock);
        LockContext context = new LockContext(Duration.ofSeconds(1), "order");
        Thread.currentThread().interrupt();
        try {
            assertThrows(InterruptedException.class, () -> executor.execute(context, () -> {
                throw new AssertionError("callback must not run after interruption");
            }));
        } finally {
            Thread.interrupted();
        }
        assertFalse(lock.isLocked());
    }

    @Test
    void shouldReportSuccessfulVoidExecutionAndReleaseLock() throws Exception {
        ReentrantLock lock = new ReentrantLock();
        DefaultLockExecutor executor = new DefaultLockExecutor(names -> lock);
        boolean executed = executor.execute(new LockContext("order"), () -> {
            assertTrue(lock.isHeldByCurrentThread());
        });

        assertTrue(executed);
        assertFalse(lock.isLocked());
    }

    @Test
    void shouldResolveLockNameAndReturnCallbackResult() throws Exception {
        ReentrantLock lock = new ReentrantLock();
        DefaultLockExecutor executor = new DefaultLockExecutor(lockNames -> {
            assertArrayEquals(new String[]{"create-order", "1001"}, lockNames);
            return lock;
        });

        Optional<String> result = executor.execute(
                new LockContext("create-order", "1001"),
                () -> "created"
        );

        assertEquals(Optional.of("created"), result);
        assertFalse(lock.isLocked());
    }

    @Test
    void shouldNotRunCallbackWhenLockCannotBeAcquired() throws Exception {
        AtomicBoolean callbackCalled = new AtomicBoolean();
        DefaultLockExecutor executor = new DefaultLockExecutor(lockName -> new UnavailableLock());

        boolean executed = executor.execute(new LockContext("create-order", "1001"), () -> {
            callbackCalled.set(true);
        });

        assertFalse(executed);
        assertFalse(callbackCalled.get());
    }

    @Test
    void shouldReleaseLockWhenCallbackFails() {
        ReentrantLock lock = new ReentrantLock();
        DefaultLockExecutor executor = new DefaultLockExecutor(lockName -> lock);

        assertThrows(IllegalStateException.class, () -> executor.execute(
                new LockContext("create-order", "1001"),
                () -> {
                    throw new IllegalStateException("failed");
                }
        ));
        assertFalse(lock.isLocked());
    }

    @Test
    void shouldRejectNullLockProvider() {
        FrameworkException exception = assertThrows(FrameworkException.class, () -> new DefaultLockExecutor(null));
        assertEquals("lockProvider must not be null", exception.getMessage());
    }

    @Test
    void shouldRejectNullLockFromProviderBeforeRunningCallback() {
        DefaultLockExecutor executor = new DefaultLockExecutor(lockNames -> null);
        AtomicBoolean callbackCalled = new AtomicBoolean();

        FrameworkException exception = assertThrows(FrameworkException.class,
                () -> executor.execute(new LockContext("create-order"), () -> {
                    callbackCalled.set(true);
                }));

        assertEquals("100002", exception.getErrorCode());
        assertFalse(callbackCalled.get());
    }

    @Test
    void shouldRejectNullContext() {
        DefaultLockExecutor executor = new DefaultLockExecutor(lockNames -> new ReentrantLock());
        Callable<String> callback = () -> "created";

        FrameworkException exception = assertThrows(
                FrameworkException.class,
                () -> executor.execute(null, callback)
        );
        assertEquals("context must not be null", exception.getMessage());
    }

    @Test
    void shouldRejectNullCallback() {
        DefaultLockExecutor executor = new DefaultLockExecutor(lockNames -> new ReentrantLock());

        assertThrows(
                FrameworkException.class,
                () -> executor.execute(new LockContext("create-order"), (Callable<String>) null)
        );
    }

    private static final class UnavailableLock extends ReentrantLock {

        @Override
        public boolean tryLock() {
            return false;
        }

        @Override
        public boolean tryLock(long timeout, java.util.concurrent.TimeUnit unit) {
            return false;
        }
    }
}
