import com.cloud.framework.id.LongIdGenerator;
import com.cloud.framework.kernel.error.FrameworkException;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    public Boolean call() {
        LongIdGenerator generator = name -> 8L;
        try {
            generator.nextLongId(" ");
            return false;
        } catch (FrameworkException failure) {
            return "100001".equals(failure.getErrorCode()) && generator.nextLongId("order") == 8L;
        }
    }
}
