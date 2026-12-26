import com.cloud.framework.domain.EntityId;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    static final class Id extends EntityId<Long> {
        Id(Long value) {
            super(value);
        }
    }

    public Boolean call() {
        return new Id(7L).value() == 7L;
    }
}
