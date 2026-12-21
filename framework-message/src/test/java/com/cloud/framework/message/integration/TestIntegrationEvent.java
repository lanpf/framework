package com.cloud.framework.message.integration;

import java.time.Instant;

record TestIntegrationEvent(
        String getEventId,
        String getEventType,
        Instant getOccurredAt,
        String getAggregateType,
        String getAggregateId
) implements IntegrationEvent {
}
