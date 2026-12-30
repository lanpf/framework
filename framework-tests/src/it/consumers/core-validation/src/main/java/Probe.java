import com.cloud.framework.core.request.AuthenticatedSessionClientAppRequest;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.util.List;
import java.util.concurrent.Callable;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;

public class Probe implements Callable<Boolean> {
    public Boolean call() {
        try (ValidatorFactory factory = Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory()) {
            AuthenticatedSessionClientAppRequest request = new AuthenticatedSessionClientAppRequest("app", null, null, "", null, " ");
            return factory.getValidator().validate(request).stream()
                    .map(violation -> violation.getPropertyPath().toString())
                    .sorted().toList().equals(List.of("clientId", "sessionId", "userId"));
        }
    }
}
