import com.cloud.framework.message.DelayedOperations;
import com.cloud.framework.message.PartitionedOperations;
import com.cloud.framework.message.integration.DefaultIntegrationEvent;
import com.cloud.framework.message.integration.IntegrationEvent;
import com.cloud.framework.message.integration.IntegrationEventOutbox;
import com.cloud.framework.message.integration.IntegrationEventPublisher;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.executable.ExecutableValidator;
import jakarta.validation.constraints.NotBlank;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.concurrent.Callable;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;

public class Probe implements Callable<Boolean> {
    private record Data(@NotBlank String name) {}

    public Boolean call() throws NoSuchMethodException {
        IntegrationEventPublisher publisher = event -> {};
        IntegrationEventOutbox outbox = events -> {};
        Method append = IntegrationEventOutbox.class.getMethod("appendAll", List.class);
        Method method = IntegrationEventPublisher.class.getMethod("publish", IntegrationEvent.class);
        try (ValidatorFactory factory = Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory()) {
            ExecutableValidator validator = factory.getValidator().forExecutables();
            Method batch = IntegrationEventPublisher.class.getMethod("publishAll", List.class);
            var first = new DefaultIntegrationEvent<>("a", "created", Instant.EPOCH, "order", "1", new Data("a"));
            var other = new DefaultIntegrationEvent<>("b", "changed", Instant.EPOCH, "user", "2", 2);
            var invalid = new DefaultIntegrationEvent<>("c", "created", Instant.EPOCH, "order", "1", new Data(""));
            var missing = new DefaultIntegrationEvent<>("d", "changed", Instant.EPOCH, "order", "2", null);
            var second = new DefaultIntegrationEvent<>("e", "paid", Instant.EPOCH, "order", "2", 42);
            return rejectsNullElement(validator, DelayedOperations.class)
                    && rejectsNullElement(validator, PartitionedOperations.class)
                    && validator.validateParameters(publisher, method, new Object[]{null}).size() == 1
                    && validator.validateParameters(publisher, method, new Object[]{first}).isEmpty()
                    && validator.validateParameters(publisher, batch, new Object[]{List.of(first, other)}).size() == 1
                    && validator.validateParameters(outbox, append, new Object[]{List.of(first, other)}).size() == 1
                    && validator.validateParameters(outbox, append, new Object[]{List.of(first, missing)}).size() == 1
                    && validator.validateParameters(outbox, append, new Object[]{List.of(first, second)}).isEmpty()
                    && validator.validateParameters(publisher, method, new Object[]{invalid}).size() == 1;
        }
    }

    private static boolean rejectsNullElement(ExecutableValidator validator, Class<?> port)
            throws NoSuchMethodException {
        Method send = port.getMethod("convertAndSendBatch", String.class, List.class, Function.class);
        Object sender = Proxy.newProxyInstance(port.getClassLoader(), new Class<?>[]{port}, (proxy, method, args) -> {
            throw new AssertionError("Validation must not send messages");
        });
        Object[] batch = {"orders", Arrays.asList("first", null), Function.identity()};
        var violations = validator.validateParameters(sender, send, batch);
        return violations.size() == 1 && violations.iterator().next().getPropertyPath().toString().contains("[1]");
    }
}
