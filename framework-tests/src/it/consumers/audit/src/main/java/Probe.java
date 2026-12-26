import com.cloud.framework.audit.Audit;
import com.cloud.framework.audit.AuditPolicy;
import com.cloud.framework.audit.AuditRecord;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    @Audit(resourceType = "order", action = "read", policy = AuditPolicy.REQUIRED)
    public Boolean call() throws NoSuchMethodException {
        AuditRecord entry = new Entry("tester", java.time.Instant.EPOCH, "order", "read",
                AuditPolicy.REQUIRED, AuditRecord.Outcome.SUCCESS, null, "{}", "{}");
        return getClass().getMethod("call").getAnnotation(Audit.class).policy() == AuditPolicy.REQUIRED
                && entry.policy() == AuditPolicy.REQUIRED && entry.correlationId() == null && "{}".equals(entry.input()) && "{}".equals(entry.output());
    }

    record Entry(String getPrincipal, java.time.Instant getTimestamp, String getResourceType, String getAction,
                 AuditPolicy getPolicy, Outcome getOutcome, String getCorrelationId, String getInput, String getOutput) implements AuditRecord {
    }
}
