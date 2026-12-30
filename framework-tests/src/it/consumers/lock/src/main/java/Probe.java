import com.cloud.framework.kernel.error.FrameworkException;
import com.cloud.framework.lock.DefaultLockExecutor;
import com.cloud.framework.lock.LockContext;
import com.cloud.framework.lock.LockExecutor;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.locks.ReentrantLock;

public class Probe implements Callable<Boolean> {
    public Boolean call() throws Exception {
        ReentrantLock lock = new ReentrantLock();
        LockExecutor executor = new DefaultLockExecutor(keys -> lock);
        LockContext context = new LockContext("key");
        if (!executor.execute(context, () -> "ok").equals(Optional.of("ok")) || lock.isLocked()) {
            return false;
        }
        try {
            executor.execute(context, (LockExecutor.ThrowingRunnable) null);
            return false;
        } catch (FrameworkException failure) {
            if (!"100001".equals(failure.getErrorCode())) {
                return false;
            }
        }
        try {
            executor.execute(context, () -> null);
            return false;
        } catch (FrameworkException failure) {
            return "100002".equals(failure.getErrorCode()) && !lock.isLocked();
        }
    }
}
