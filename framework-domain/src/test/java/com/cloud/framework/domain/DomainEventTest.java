package com.cloud.framework.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class DomainEventTest {

    private static final class OrderCreatedEvent extends AbstractDomainEvent {

        private OrderCreatedEvent(Instant occurredAt) {
            super(occurredAt);
        }
    }

    @Test
    void shouldExposeTheSameEventsThroughBothEffectAccessors() {
        List<DomainEvent> events = List.of(new OrderCreatedEvent(Instant.EPOCH));
        DomainEffect effect = () -> events;

        assertThat(effect.getEvents()).isSameAs(effect.events());
    }

    @Test
    void shouldDeriveEventTypeFromSimpleClassName() {
        OrderCreatedEvent event = new OrderCreatedEvent(Instant.EPOCH);

        assertThat(event.eventType()).isEqualTo("OrderCreatedEvent");
        assertThat(event.getEventType()).isEqualTo("OrderCreatedEvent");
    }
}
