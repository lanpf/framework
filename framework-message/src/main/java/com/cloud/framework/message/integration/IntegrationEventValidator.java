package com.cloud.framework.message.integration;

import com.cloud.framework.kernel.validation.Require;

import java.util.List;

/** 发布与 Outbox 适配器在无方法校验的调用路径上复用的事件完整性检查。 */
public final class IntegrationEventValidator {

    private IntegrationEventValidator() {
    }

    public static void validate(IntegrationEvent event) {
        validatedIdentity(event);
    }

    /** 仅检查批次及事件字段。聚合归属、路由和全局唯一性由相应适配器和事件创建方负责。 */
    public static void validateBatch(List<? extends IntegrationEvent> events) {
        Require.notEmpty(events, "events must not be null or empty");
        Require.noNulls(events, "events must not contain null elements");
        events.forEach(IntegrationEventValidator::validate);
    }

    static Identity validatedIdentity(IntegrationEvent event) {
        Require.notNull(event, "event must not be null");
        Require.notNull(event.getOccurredAt(), "event.occurredAt must not be null");
        return new Identity(
                Require.notBlank(event.getEventId(), "event.eventId must not be blank"),
                Require.notBlank(event.getEventType(), "event.eventType must not be blank"),
                Require.notBlank(event.getAggregateType(), "event.aggregateType must not be blank"),
                Require.notBlank(event.getAggregateId(), "event.aggregateId must not be blank")
        );
    }

    record Identity(String eventId, String eventType, String aggregateType, String aggregateId) {
    }
}
