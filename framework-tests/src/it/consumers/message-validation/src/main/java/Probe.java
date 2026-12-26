import com.cloud.framework.message.integration.IntegrationEvent;
import com.cloud.framework.message.integration.IntegrationEventPublisher;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.executable.ExecutableValidator;
import java.lang.reflect.Method;
import java.util.concurrent.Callable;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;

public class Probe implements Callable<Boolean> {
    public Boolean call() throws NoSuchMethodException {
        IntegrationEventPublisher publisher = event -> {};
        Method method = IntegrationEventPublisher.class.getMethod("publish", IntegrationEvent.class);
        try (ValidatorFactory factory = Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory()) {
            ExecutableValidator validator = factory.getValidator().forExecutables();
            return validator.validateParameters(publisher, method, new Object[]{null}).size() == 1;
        }
    }
}
