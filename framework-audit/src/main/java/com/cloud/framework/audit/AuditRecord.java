package com.cloud.framework.audit;

import java.time.Instant;
import java.util.Map;

/** 一次审计调用结束时形成的记录。 */
public interface AuditRecord {

    /** 调用前冻结的入参映射，未选取字段时为空映射。 */
    String INPUT = "input";

    /** 调用结束后冻结的出参映射，未选取字段时为空映射。 */
    String OUTPUT = "output";

    /** 外部关联标识，未提供时省略此键。 */
    String CORRELATION_ID = "correlationId";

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

    /**
     * 载荷始终包含 {@link #INPUT} 和 {@link #OUTPUT}，可选的 {@link #CORRELATION_ID} 与两者同级。
     * 构造方须在各自的提取时点隔离可变值，包括嵌套容器，不能只包装最外层映射。
     * 只记录允许审计的字段，敏感值在进入快照前按统一策略处理。
     *
     * @return 与业务对象后续变更隔离的只读载荷快照
     */
    Map<String, Object> getPayload();

    default Map<String, Object> payload() {
        return getPayload();
    }

    /** 被审计操作的最终结果。 */
    enum Outcome {
        /** 方法正常返回且判定成功。 */
        SUCCESS,
        /** 方法正常返回但判定失败，或方法抛出异常。 */
        FAILURE
    }
}
