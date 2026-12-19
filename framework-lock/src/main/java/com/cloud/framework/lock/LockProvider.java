package com.cloud.framework.lock;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.concurrent.locks.Lock;

@FunctionalInterface
public interface LockProvider {

    /** 接收 LockContext 已逐项校验的非空白键段。 */
    @NotNull
    Lock obtain(@NotEmpty String... lockNames);
}
