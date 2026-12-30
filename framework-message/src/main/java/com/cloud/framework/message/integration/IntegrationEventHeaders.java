package com.cloud.framework.message.integration;

import java.util.HashMap;
import java.util.Map;

public final class IntegrationEventHeaders {
    private IntegrationEventHeaders() {
    }

    /** 从已校验的事件提取四个身份头，发生时间留在正文中。 */
    public static Map<String, Object> from(IntegrationEvent<?> event) {
        return from(event.eventId(), event.eventType(), event.aggregateType(), event.aggregateId());
    }

    /** 使用已校验的快照身份构造消息头，无需重建事件。 */
    public static Map<String, Object> from(String eventId, String eventType, String aggregateType, String aggregateId) {
        Map<String, Object> headers = new HashMap<>();
        headers.put(IntegrationEventMessageHeaders.EVENT_ID, eventId);
        headers.put(IntegrationEventMessageHeaders.EVENT_TYPE, eventType);
        headers.put(IntegrationEventMessageHeaders.AGGREGATE_ID, aggregateId);
        headers.put(IntegrationEventMessageHeaders.AGGREGATE_TYPE, aggregateType);
        return headers;
    }
}
