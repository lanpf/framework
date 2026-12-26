import com.cloud.framework.id.LongIdGenerator;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    public Boolean call() {
        LongIdGenerator generator = name -> 8L;
        return generator.nextLongId("order") == 8L;
    }
}
