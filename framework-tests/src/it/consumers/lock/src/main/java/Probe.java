import com.cloud.framework.lock.LockContext;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    public Boolean call() {
        return "key".equals(new LockContext("key").lockNames()[0]);
    }
}
