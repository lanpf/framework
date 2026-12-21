package com.cloud.framework.message.integration;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.executable.ExecutableValidator;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IntegrationEventValidationTest {

    @Test
    void shouldCascadeToAllFiveFieldsOnPublisherAndOutboxPorts() throws NoSuchMethodException {
        IntegrationEventPublisher publisher = event -> {};
        IntegrationEventOutbox outbox = events -> {};
        Method publish = IntegrationEventPublisher.class.getMethod("publish", IntegrationEvent.class);
        Method publishAll = IntegrationEventPublisher.class.getMethod("publishAll", List.class);
        Method append = IntegrationEventOutbox.class.getMethod("appendAll", List.class);
        TestIntegrationEvent invalid = new TestIntegrationEvent(" ", null, null, "", " ");
        TestIntegrationEvent valid = new TestIntegrationEvent("event", "changed", Instant.EPOCH, "order", "order-1");

        try (ValidatorFactory factory = Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory()) {
            ExecutableValidator validator = factory.getValidator().forExecutables();
            assertThat(validator.validateParameters(publisher, publish, new Object[]{valid})).isEmpty();
            assertThat(validator.validateParameters(publisher, publish, new Object[]{null})).hasSize(1);
            assertThat(validator.validateParameters(publisher, publish, new Object[]{invalid})).hasSize(5);
            assertBatchConstraints(validator, publisher, publishAll, valid, invalid);
            assertBatchConstraints(validator, outbox, append, valid, invalid);
        }
    }

    private static <T> void assertBatchConstraints(ExecutableValidator validator, T port, Method method,
                                                   TestIntegrationEvent valid, TestIntegrationEvent invalid) {
        assertThat(validator.validateParameters(port, method, new Object[]{List.of(valid)})).isEmpty();
        assertThat(validator.validateParameters(port, method, new Object[]{null})).hasSize(1);
        assertThat(validator.validateParameters(port, method, new Object[]{List.of()})).hasSize(1);
        assertThat(validator.validateParameters(port, method, new Object[]{Collections.singletonList(null)})).hasSize(1);
        assertThat(validator.validateParameters(port, method, new Object[]{List.of(valid, invalid)})).hasSize(5);
    }
}
