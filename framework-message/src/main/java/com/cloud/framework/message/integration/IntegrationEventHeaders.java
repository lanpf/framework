package com.cloud.framework.message.integration;

import java.util.HashMap;
import java.util.Map;

public final class IntegrationEventHeaders {
    private IntegrationEventHeaders() {
    }

    /** 校验完整事件后仅写入四个身份头，发生时间留在载荷中。 */
    public static Map<String, Object> from(IntegrationEvent event) {
        IntegrationEventValidator.Identity identity = IntegrationEventValidator.validatedIdentity(event);
        Map<String, Object> headers = new HashMap<>();
        headers.put(IntegrationEventMessageHeaders.EVENT_ID, identity.eventId());
        headers.put(IntegrationEventMessageHeaders.EVENT_TYPE, identity.eventType());
        headers.put(IntegrationEventMessageHeaders.AGGREGATE_ID, identity.aggregateId());
        headers.put(IntegrationEventMessageHeaders.AGGREGATE_TYPE, identity.aggregateType());
        return headers;
    }
}
