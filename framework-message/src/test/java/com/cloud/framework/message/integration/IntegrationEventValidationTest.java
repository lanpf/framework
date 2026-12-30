package com.cloud.framework.message.integration;

import com.cloud.framework.message.integration.validation.SingleAggregateType;
import com.cloud.framework.message.integration.validation.SingleAggregateTypeValidator;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.executable.ExecutableValidator;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IntegrationEventValidationTest {

    @Test
    void shouldValidateAllSixPropertiesOnPublisherAndOutboxPorts() throws NoSuchMethodException {
        IntegrationEventPublisher publisher = event -> {};
        IntegrationEventOutbox outbox = events -> {};
        Method publish = IntegrationEventPublisher.class.getMethod("publish", IntegrationEvent.class);
        Method publishAll = IntegrationEventPublisher.class.getMethod("publishAll", List.class);
        Method append = IntegrationEventOutbox.class.getMethod("appendAll", List.class);
        var invalid = new DefaultIntegrationEvent<String>(" ", null, null, "", " ", null);
        var valid = new DefaultIntegrationEvent<>("event", "changed", Instant.EPOCH, "order", "order-1", "data");

        try (ValidatorFactory factory = Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory()) {
            ExecutableValidator validator = factory.getValidator().forExecutables();
            assertThat(validator.validateParameters(publisher, publish, new Object[]{valid})).isEmpty();
            assertThat(validator.validateParameters(publisher, publish, new Object[]{null})).hasSize(1);
            assertThat(validator.validateParameters(publisher, publish, new Object[]{invalid})).hasSize(6);
            assertBatchConstraints(validator, publisher, publishAll, valid, invalid);
            assertBatchConstraints(validator, outbox, append, valid, invalid);
        }
    }

    private static <T> void assertBatchConstraints(ExecutableValidator validator, T port, Method method,
                                                   IntegrationEvent<?> valid, IntegrationEvent<?> invalid) {
        assertThat(validator.validateParameters(port, method, new Object[]{List.of(valid)})).isEmpty();
        assertThat(validator.validateParameters(port, method, new Object[]{null})).hasSize(1);
        assertThat(validator.validateParameters(port, method, new Object[]{List.of()})).hasSize(1);
        assertThat(validator.validateParameters(port, method, new Object[]{Collections.singletonList(null)})).hasSize(1);
        assertThat(validator.validateParameters(port, method, new Object[]{List.of(valid, invalid)})).hasSize(6);
    }

    private record Data(@NotBlank String number) {}

    @Test
    void shouldDelegateAllBeanPropertiesAndCascadeIntoPayload() {
        var event = new DefaultIntegrationEvent<>("1", "created", Instant.EPOCH, "order", "a", new Data(" "));
        assertThat(event.getEventId()).isEqualTo(event.eventId());
        assertThat(event.getEventType()).isEqualTo(event.eventType());
        assertThat(event.getOccurredAt()).isEqualTo(event.occurredAt());
        assertThat(event.getAggregateType()).isEqualTo(event.aggregateType());
        assertThat(event.getAggregateId()).isEqualTo(event.aggregateId());
        assertThat(event.getPayload()).isSameAs(event.payload());
        try (ValidatorFactory factory = Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory()) {
            var validator = factory.getValidator();
            assertThat(validator.validate(event)).extracting(v -> v.getPropertyPath().toString())
                    .containsExactly("payload.number");
            assertThat(validator.validate(new DefaultIntegrationEvent<>("1", "created", Instant.EPOCH,
                    "order", "a", null))).extracting(v -> v.getPropertyPath().toString()).containsExactly("payload");
        }
    }

    @Test
    void shouldApplyDestinationAndNestedConstraintsToBothBatchPorts() throws NoSuchMethodException {
        IntegrationEventPublisher publisher = event -> {};
        IntegrationEventOutbox outbox = events -> {};
        var first = new DefaultIntegrationEvent<>("1", "created", Instant.EPOCH, "order", "a", "ok");
        var second = new DefaultIntegrationEvent<>("2", "changed", Instant.EPOCH, "order", "b", 42);
        var other = new DefaultIntegrationEvent<>("3", "paid", Instant.EPOCH, "payment", "a", "ok");
        var invalid = new DefaultIntegrationEvent<>("4", "changed", Instant.EPOCH, "order", "b", new Data(""));
        try (ValidatorFactory factory = Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory()) {
            var validator = factory.getValidator().forExecutables();
            for (Object port : List.of(publisher, outbox)) {
                Method method = port == publisher ? IntegrationEventPublisher.class.getMethod("publishAll", List.class)
                        : IntegrationEventOutbox.class.getMethod("appendAll", List.class);
                assertThat(validator.validateParameters(port, method, new Object[]{List.of(first, second)})).isEmpty();
                assertThat(validator.validateParameters(port, method, new Object[]{List.of(first, other)}))
                        .singleElement().satisfies(v -> assertThat(v.getConstraintDescriptor().getAnnotation())
                                .isInstanceOf(SingleAggregateType.class));
                assertThat(validator.validateParameters(port, method, new Object[]{List.of(first, invalid)}))
                        .singleElement().satisfies(v -> assertThat(v.getPropertyPath().toString())
                                .endsWith("[1].payload.number"));
            }
        }
    }

    @Test
    void shouldKeepConcurrentDestinationChecksIndependent() throws Exception {
        var check = new SingleAggregateTypeValidator();
        assertThat(check.isValid(List.of("not an event"), null)).isFalse();
        var pool = Executors.newFixedThreadPool(4);
        try {
            var barrier = new CyclicBarrier(4);
            var tasks = new ArrayList<Future<Boolean>>();
            for (String type : List.of("a", "b", "c", "d")) {
                tasks.add(pool.submit(() -> {
                    var event = new DefaultIntegrationEvent<>("id", "created", Instant.EPOCH, type, "1", "data");
                    barrier.await(5, TimeUnit.SECONDS);
                    return check.isValid(Collections.nCopies(1000, event), null);
                }));
            }
            for (var task : tasks) {
                assertThat(task.get(10, TimeUnit.SECONDS)).isTrue();
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
