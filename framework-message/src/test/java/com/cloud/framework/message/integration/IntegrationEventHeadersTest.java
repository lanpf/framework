package com.cloud.framework.message.integration;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IntegrationEventHeadersTest {

    @Test
    void shouldUseTheSameFourHeadersForSnapshotIdentity() {
        assertEquals(IntegrationEventHeaders.from(new DefaultIntegrationEvent<>("id", "order.created", Instant.EPOCH,
                "order", "1", "data")), IntegrationEventHeaders.from("id", "order.created", "order", "1"));
    }

    @Test
    void shouldContainOnlyIntegrationEventHeaders() {
        IntegrationEvent<?> event = new DefaultIntegrationEvent<>("event-1", "person.changed", Instant.EPOCH,
                "person", "person-1", "data");
        Map<String, Object> headers = IntegrationEventHeaders.from(event);

        assertEquals(Map.of(
                "x-event-id", "event-1",
                "x-event-type", "person.changed",
                "x-aggregate-id", "person-1",
                "x-aggregate-type", "person"
        ), headers);
    }
}
