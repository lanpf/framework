package com.cloud.framework.message.integration;

import com.cloud.framework.kernel.error.FrameworkException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IntegrationEventHeadersTest {

    @Test
    void shouldContainOnlyIntegrationEventHeaders() {
        IntegrationEvent event = new TestIntegrationEvent("event-1", "person.changed", Instant.EPOCH, "person", "person-1");
        Map<String, Object> headers = IntegrationEventHeaders.from(event);

        assertEquals(4, headers.size());
        assertEquals("event-1", headers.get(IntegrationEventMessageHeaders.EVENT_ID));
        assertEquals("person.changed", headers.get(IntegrationEventMessageHeaders.EVENT_TYPE));
        assertEquals("person-1", headers.get(IntegrationEventMessageHeaders.AGGREGATE_ID));
        assertEquals("person", headers.get(IntegrationEventMessageHeaders.AGGREGATE_TYPE));
    }

    @Test
    void shouldRejectMissingEventBeforeReadingHeaders() {
        FrameworkException exception = assertThrows(FrameworkException.class, () -> IntegrationEventHeaders.from(null));

        assertEquals("100001", exception.getErrorCode());
    }

    @Test
    void shouldRejectMissingOrBlankIdentityFieldsWithoutEchoingValues() {
        for (String invalid : Arrays.asList(null, "", "  ", "\t")) {
            assertInvalid(new TestIntegrationEvent(invalid, "type", Instant.EPOCH, "person", "id"), "eventId");
            assertInvalid(new TestIntegrationEvent("id", invalid, Instant.EPOCH, "person", "id"), "eventType");
            assertInvalid(new TestIntegrationEvent("id", "type", Instant.EPOCH, invalid, "id"), "aggregateType");
            assertInvalid(new TestIntegrationEvent("id", "type", Instant.EPOCH, "person", invalid), "aggregateId");
        }
    }

    @Test
    void shouldRejectMissingOccurrenceTimeEvenThoughItIsNotAHeader() {
        assertInvalid(new TestIntegrationEvent("id", "type", null, "person", "id"), "occurredAt");
    }

    private static void assertInvalid(TestIntegrationEvent event, String field) {
        FrameworkException failure = assertThrows(FrameworkException.class, () -> IntegrationEventHeaders.from(event));
        assertEquals("100001", failure.getErrorCode());
        String constraint = field.equals("occurredAt") ? "null" : "blank";
        assertEquals("event." + field + " must not be " + constraint, failure.getMessage());
    }
}
