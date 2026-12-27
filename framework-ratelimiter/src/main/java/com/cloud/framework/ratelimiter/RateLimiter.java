package com.cloud.framework.ratelimiter;

/** 线程安全的按键限频器。一次成功申请消费一个许可，调用方无需归还。 */
@FunctionalInterface
public interface RateLimiter<K> {

    /**
     * 尝试获取许可，不等待后续额度。键非空，参与限频期间必须保持稳定的相等性和哈希值。
     * 键的相等性和哈希计算应快速、无阻塞，不得重入限频器。优先使用轻量不可变键。
     * 不等待许可不代表无锁、无竞争、保证公平或具有固定的调用延迟上限。
     * 策略拒绝（包括本地键容量不足）返回 false，基础设施故障应以异常传播。
     */
    boolean tryAcquire(K key);
}
