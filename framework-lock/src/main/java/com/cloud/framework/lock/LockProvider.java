package com.cloud.framework.lock;

import java.util.concurrent.locks.Lock;

@FunctionalInterface
public interface LockProvider {

    /** 实现须在归一化前拒绝 null、空数组和任一 null 或空白键段，返回非空锁。 */
    Lock obtain(String... lockNames);
}
