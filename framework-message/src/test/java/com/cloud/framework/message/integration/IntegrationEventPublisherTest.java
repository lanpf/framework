package com.cloud.framework.message.integration;

import com.cloud.framework.kernel.error.FrameworkException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IntegrationEventPublisherTest {

    @Test
    void shouldRejectNullOrEmptyBatchBeforePublishing() {
        List<IntegrationEvent> published = new ArrayList<>();
        IntegrationEventPublisher publisher = published::add;

        assertThatThrownBy(() -> publisher.publishAll(null))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001")
                .hasMessage("events must not be null or empty");
        assertThatThrownBy(() -> publisher.publishAll(List.of()))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001")
                .hasMessage("events must not be null or empty");
        assertThat(published).isEmpty();
    }

    @Test
    void shouldPublishBatchInInputOrder() {
        List<IntegrationEvent> published = new ArrayList<>();
        IntegrationEventPublisher publisher = published::add;
        IntegrationEvent first = new TestEvent("first");
        IntegrationEvent second = new TestEvent("second");

        publisher.publishAll(List.of(first, second));

        assertThat(published).containsExactly(first, second);
    }

    @Test
    void shouldRejectNullBatchElementBeforePublishingAnyEvent() {
        List<IntegrationEvent> published = new ArrayList<>();
        IntegrationEventPublisher publisher = published::add;

        assertThatThrownBy(() -> publisher.publishAll(Arrays.asList(new TestEvent("first"), null)))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001");
        assertThat(published).isEmpty();
    }

    @Test
    void shouldCheckTheWholeBatchBeforeTheFirstPublication() {
        List<IntegrationEvent> published = new ArrayList<>();
        IntegrationEventPublisher publisher = published::add;

        assertThatThrownBy(() -> publisher.publishAll(List.of(new TestEvent("first"), new TestEvent(" "))))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001");
        assertThat(published).isEmpty();
    }

    @Test
    void shouldStopAtTheFirstPublicationFailureAndPropagateIt() {
        List<IntegrationEvent> attempted = new ArrayList<>();
        IllegalStateException failure = new IllegalStateException("publisher unavailable");
        IntegrationEvent first = new TestEvent("first");
        IntegrationEvent second = new TestEvent("second");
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

    private record TestEvent(String getEventId) implements IntegrationEvent {
        @Override
        public Instant getOccurredAt() {
            return Instant.EPOCH;
        }

        @Override
        public String getAggregateType() {
            return "test";
        }

        @Override
        public String getAggregateId() {
            return "aggregate";
        }
    }
}
