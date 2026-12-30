package com.cloud.framework.message;

import static org.assertj.core.api.Assertions.assertThat;

import com.cloud.framework.message.support.MessageQueueSelector;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.executable.ExecutableValidator;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class MessagePortValidationTest {
    private static final ValidatorFactory FACTORY = Validation.byDefaultProvider().configure()
            .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory();

    private record Payload(@NotBlank String value) {}

    @AfterAll
    static void closeFactory() {
        FACTORY.close();
    }

    @Test
    void shouldLeavePartitionSelectionIndependentOfMethodValidation() {
        assertThat(FACTORY.getValidator().getConstraintsForClass(MessageQueueSelector.class)
                .getConstraintsForMethod("select", Integer.class, Object.class)).isNull();
    }

    static Stream<Method> sends() {
        return Stream.of(PartitionedOperations.class, DelayedOperations.class)
                .flatMap(port -> Arrays.stream(port.getDeclaredMethods()))
                .filter(method -> method.getName().equals("convertAndSend")
                        || method.getName().equals("convertAndSendBatch"));
    }

    @ParameterizedTest
    @MethodSource("sends")
    void shouldCheckEachOverloadBeforeExtractionWithoutCascadingIntoBusinessData(Method method) {
        Class<?> port = method.getDeclaringClass();
        Object sender = Proxy.newProxyInstance(port.getClassLoader(), new Class<?>[]{port}, (proxy, call, args) -> {
            throw new AssertionError("Validation must not invoke the sender");
        });
        ExecutableValidator validator = FACTORY.getValidator().forExecutables();
        Object[] arguments = new Object[method.getParameterCount()];
        boolean batch = method.getParameterTypes()[1] == List.class;
        Payload payload = new Payload("");
        arguments[0] = "orders";
        arguments[1] = batch ? List.of(payload) : payload;
        Arrays.fill(arguments, 2, arguments.length, (Function<Object, Object>) source -> {
            throw new AssertionError("Validation must not invoke extractors");
        });
        assertThat(validator.validateParameters(sender, method, arguments)).isEmpty();
        for (int index = 0; index < arguments.length; index++) {
            Object[] invalid = arguments.clone();
            invalid[index] = null;
            assertThat(validator.validateParameters(sender, method, invalid)).as("parameter %d", index).hasSize(1);
        }
        arguments[0] = " ";
        assertThat(validator.validateParameters(sender, method, arguments)).hasSize(1);
        if (batch) {
            arguments[0] = "orders";
            arguments[1] = List.of();
            assertThat(validator.validateParameters(sender, method, arguments)).hasSize(1);
            arguments[1] = Arrays.asList(payload, null);
            assertThat(validator.validateParameters(sender, method, arguments)).singleElement()
                    .satisfies(violation -> assertThat(violation.getPropertyPath().toString()).contains("[1]"));
        }
    }
}
