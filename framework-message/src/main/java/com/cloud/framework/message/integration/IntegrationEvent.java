package com.cloud.framework.message.integration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.io.Serializable;
import java.time.Instant;

public interface IntegrationEvent extends Serializable {
    default String eventId() {
        return getEventId();
    }

    default String eventType() {
        return getEventType();
    }

    default Instant occurredAt() {
        return getOccurredAt();
    }

    default String aggregateType() {
        return getAggregateType();
    }

    default String aggregateId() {
        return getAggregateId();
    }

    @NotBlank
    String getEventId();

    @NotBlank
    default String getEventType() {
        return getClass().getSimpleName();
    }

    @NotNull
    Instant getOccurredAt();

    @NotBlank
    String getAggregateType();

    @NotBlank
    String getAggregateId();
}
