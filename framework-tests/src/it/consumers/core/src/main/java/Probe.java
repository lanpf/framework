import com.cloud.framework.core.response.Result;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    public Boolean call() {
        return "ok".equals(Result.success("ok").getData());
    }
}
