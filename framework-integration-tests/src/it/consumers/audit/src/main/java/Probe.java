import com.cloud.framework.audit.AuditRecord;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    public Boolean call() {
        return AuditRecord.Outcome.valueOf("SUCCESS") == AuditRecord.Outcome.SUCCESS;
    }
}
