package com.cloud.framework.lock;

import com.cloud.framework.kernel.validation.Require;

import java.util.Optional;
import java.util.concurrent.Callable;

@FunctionalInterface
public interface LockExecutor {

    /**
     * 实现须在取锁前检查上下文和回调非空。未获锁时返回空 Optional，回调不会执行。获锁后回调必须返回非空值；
     * 返回 null 表示已执行但违反结果契约，抛出非法状态异常。无返回值操作使用 ThrowingRunnable。
     */
    <T> Optional<T> execute(LockContext context, Callable<T> callable) throws Exception;

    default boolean execute(LockContext context, ThrowingRunnable runnable) throws Exception {
        Require.notNull(runnable, "runnable must not be null");
        return execute(context, () -> {
            runnable.run();
            return Boolean.TRUE;
        }).orElse(false);
    }

    @FunctionalInterface
    interface ThrowingRunnable {

        void run() throws Exception;
    }
}
