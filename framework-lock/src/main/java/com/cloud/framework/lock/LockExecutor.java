package com.cloud.framework.lock;

import com.cloud.framework.kernel.validation.Require;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.Optional;
import java.util.concurrent.Callable;

@FunctionalInterface
public interface LockExecutor {

    /**
     * 未获锁时返回空 Optional，回调不会执行。获锁后回调必须返回非空值；
     * 返回 null 表示已执行但违反结果契约，抛出非法状态异常。无返回值操作使用 ThrowingRunnable。
     */
    <T> Optional<T> execute(@NotNull @Valid LockContext context, @NotNull Callable<T> callable) throws Exception;

    default boolean execute(
            @NotNull @Valid LockContext context,
            @NotNull ThrowingRunnable runnable
    ) throws Exception {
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
