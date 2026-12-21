import com.cloud.framework.message.support.ConsistentHashMessageQueueSelector;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    public Boolean call() {
        int partition = new ConsistentHashMessageQueueSelector().select(4, "order-1");
        return partition >= 0 && partition < 4;
    }
}
