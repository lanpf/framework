package com.cloud.framework.message.integration;

import java.time.Instant;

/** 浅不可变的默认事件。调用方负责保证业务数据在发布及追加期间稳定。 */
public record DefaultIntegrationEvent<T>(
        String eventId,
        String eventType,
        Instant occurredAt,
        String aggregateType,
        String aggregateId,
        T payload
) implements IntegrationEvent<T> {
}
