import com.cloud.framework.persistence.naming.PersistenceTableNaming;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    public Boolean call() {
        return "t_order".equals(PersistenceTableNaming.apply("orderDO", "t_", "DO"));
    }
}
