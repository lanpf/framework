package com.cloud.framework.audit;

import java.time.Instant;

/** 一次审计调用结束时形成的记录。 */
public interface AuditRecord {

    /** @return 本次调用声明的非空审计策略，供写入器选择保障方式 */
    AuditPolicy getPolicy();

    default AuditPolicy policy() {
        return getPolicy();
    }

    /** @return 执行操作的主体标识 */
    String getPrincipal();

    default String principal() {
        return getPrincipal();
    }

    /** @return 调用结束时生成记录的时间 */
    Instant getTimestamp();

    default Instant timestamp() {
        return getTimestamp();
    }

    /** @return 操作涉及的主要资源类型 */
    String getResourceType();

    default String resourceType() {
        return getResourceType();
    }

    /** @return 执行的动作标识 */
    String getAction();

    default String action() {
        return getAction();
    }

    /** @return 本次操作的最终结果 */
    Outcome getOutcome();

    default Outcome outcome() {
        return getOutcome();
    }

    /** @return 外部关联标识，未提供时为 null */
    String getCorrelationId();

    default String correlationId() {
        return getCorrelationId();
    }

    /** @return 调用前冻结的入参 JSON 对象文本，无字段时为 {@code {}}，保留已声明的 null 值 */
    String getInput();

    default String input() {
        return getInput();
    }

    /** @return 调用结束时冻结的出参 JSON 对象文本，无字段时为 {@code {}}，保留已声明的 null 值 */
    String getOutput();

    default String output() {
        return getOutput();
    }

    /** 被审计操作的最终结果。 */
    enum Outcome {
        /** 方法正常返回且判定成功。 */
        SUCCESS,
        /** 方法正常返回但判定失败，或方法抛出异常。 */
        FAILURE
    }
}
