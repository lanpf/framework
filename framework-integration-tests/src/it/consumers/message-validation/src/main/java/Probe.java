import com.cloud.framework.message.integration.IntegrationEvent;
import com.cloud.framework.message.integration.IntegrationEventPublisher;
import jakarta.validation.Validation;
import java.util.concurrent.Callable;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;

public class Probe implements Callable<Boolean> {
    public Boolean call() throws NoSuchMethodException {
        IntegrationEventPublisher publisher = event -> {};
        var method = IntegrationEventPublisher.class.getMethod("publish", IntegrationEvent.class);
        try (var factory = Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory()) {
            var validator = factory.getValidator().forExecutables();
            return validator.validateParameters(publisher, method, new Object[]{null}).size() == 1;
        }
    }
}
