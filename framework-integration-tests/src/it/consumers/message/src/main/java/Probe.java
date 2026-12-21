import com.cloud.framework.kernel.error.FrameworkException;
import com.cloud.framework.message.integration.IntegrationEventPublisher;
import java.util.List;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    public Boolean call() {
        IntegrationEventPublisher publisher = event -> {
            throw new AssertionError("Unexpected publication");
        };
        try {
            publisher.publishAll(List.of());
            return false;
        } catch (FrameworkException exception) {
            return "100001".equals(exception.getErrorCode());
        }
    }
}
