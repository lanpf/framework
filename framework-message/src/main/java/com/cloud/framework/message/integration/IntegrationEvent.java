package com.cloud.framework.message.integration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.Instant;

/** 只读事件契约。record 访问器提供属性值，JavaBean getter 承载属性约束。 */
public interface IntegrationEvent<T> extends Serializable {
    String eventId();

    /** 创建方显式指定的稳定业务类型，例如 order.created。 */
    String eventType();

    Instant occurredAt();

    String aggregateType();

    String aggregateId();

    T payload();

    @NotBlank
    default String getEventId() {
        return eventId();
    }

    @NotBlank
    default String getEventType() {
        return eventType();
    }

    @NotNull
    default Instant getOccurredAt() {
        return occurredAt();
    }

    @NotBlank
    default String getAggregateType() {
        return aggregateType();
    }

    @NotBlank
    default String getAggregateId() {
        return aggregateId();
    }

    @NotNull
    @Valid
    default T getPayload() {
        return payload();
    }
}
