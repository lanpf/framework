package com.cloud.framework.audit;

/** 审计故障的处理方式，操作的原子性由应用保障。 */
public enum AuditPolicy {
    /** 普通审计故障允许降级，保留原始调用结果。 */
    BEST_EFFORT,
    /** 审计故障必须传递到应用的一致性边界。 */
    REQUIRED
}
