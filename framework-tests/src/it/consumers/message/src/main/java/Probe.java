import com.cloud.framework.kernel.error.FrameworkException;
import com.cloud.framework.message.error.MessageError;
import com.cloud.framework.message.integration.DefaultIntegrationEvent;
import com.cloud.framework.message.integration.IntegrationEvent;
import com.cloud.framework.message.integration.IntegrationEventPublisher;
import com.cloud.framework.message.integration.IntegrationEventHeaders;
import com.cloud.framework.message.support.HashMessageQueueSelector;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    private record Event(String eventId, Instant occurredAt, String aggregateType, String aggregateId,
                         String tenantId, Integer payload) implements IntegrationEvent<Integer> {
        public String eventType() {
            return "order.created";
        }
    }

    @Override
    public Boolean call() {
        List<String> published = new ArrayList<>();
        IntegrationEventPublisher publisher = event -> published.add(event.eventId());
        publisher.publishAll(List.of(
                new DefaultIntegrationEvent<>("first", "order.created", Instant.EPOCH, "order", "1", "created"),
                new Event("second", Instant.EPOCH, "order", "2", "tenant", 2)
        ));
        published.add((String) IntegrationEventHeaders.from("3", "order.created", "order", "2").get("x-event-type"));
        HashMessageQueueSelector selector = new HashMessageQueueSelector();
        try {
            selector.select(4, Map.of());
            return false;
        } catch (FrameworkException failure) {
            return "100001".equals(failure.getErrorCode())
                    && "x-partition-key is required".equals(failure.getMessage())
                    && selector.select(4, "key").equals(selector.select(4, Map.of("x-partition-key", "key")))
                    && "100400".equals(MessageError.SEND_CONFIRMATION_INTERRUPTED.errorCode())
                    && "100401".equals(MessageError.SEND_CONFIRMATION_TIMEOUT.errorCode())
                    && "100402".equals(MessageError.SEND_CONFIRMATION_FAILED.errorCode())
                    && "100403".equals(MessageError.MESSAGE_UNROUTABLE.errorCode())
                    && published.equals(List.of("first", "second", "order.created"));
        }
    }
}
