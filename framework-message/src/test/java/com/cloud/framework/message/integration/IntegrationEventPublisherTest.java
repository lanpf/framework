package com.cloud.framework.message.integration;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IntegrationEventPublisherTest {

    @Test
    void shouldPublishBatchInInputOrder() {
        List<IntegrationEvent<?>> published = new ArrayList<>();
        IntegrationEventPublisher publisher = published::add;
        IntegrationEvent<?> first = new TestEvent("first");
        IntegrationEvent<?> second = new TestEvent("second");

        publisher.publishAll(List.of(first, second));

        assertThat(published).containsExactly(first, second);
    }

    @Test
    void shouldStopAtTheFirstPublicationFailureAndPropagateIt() {
        List<IntegrationEvent<?>> attempted = new ArrayList<>();
        IllegalStateException failure = new IllegalStateException("publisher unavailable");
        IntegrationEvent<?> first = new TestEvent("first");
        IntegrationEvent<?> second = new TestEvent("second");
        IntegrationEventPublisher publisher = event -> {
            attempted.add(event);
            if (event == second) {
                throw failure;
            }
        };

        assertThatThrownBy(() -> publisher.publishAll(List.of(first, second, new TestEvent("third"))))
                .isSameAs(failure);
        assertThat(attempted).containsExactly(first, second);
    }

    private record TestEvent(String eventId) implements IntegrationEvent<String> {
        @Override
        public String payload() {
            return "data";
        }

        @Override
        public String eventType() {
            return "order.created";
        }

        @Override
        public Instant occurredAt() {
            return Instant.EPOCH;
        }

        @Override
        public String aggregateType() {
            return "test";
        }

        @Override
        public String aggregateId() {
            return "aggregate";
        }
    }
}
