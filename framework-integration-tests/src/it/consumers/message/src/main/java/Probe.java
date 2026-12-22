import com.cloud.framework.message.integration.IntegrationEvent;
import com.cloud.framework.message.integration.IntegrationEventPublisher;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    private record Event(String getEventId, Instant getOccurredAt, String getAggregateType, String getAggregateId)
            implements IntegrationEvent {
    }

    @Override
    public Boolean call() {
        List<String> published = new ArrayList<>();
        IntegrationEventPublisher publisher = event -> published.add(event.getEventId());
        publisher.publishAll(List.of(
                new Event("first", Instant.EPOCH, "order", "1"),
                new Event("second", Instant.EPOCH, "order", "2")
        ));
        return published.equals(List.of("first", "second"));
    }
}
