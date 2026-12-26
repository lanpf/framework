import com.cloud.framework.kernel.error.BizError;
import com.cloud.framework.kernel.error.ErrorCodeNamespace;
import com.cloud.framework.kernel.error.ErrorCodePrefix;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    enum Rejection implements BizError {
        DENIED;

        public ErrorCodePrefix getPrefix() {
            return new ErrorCodePrefix(ErrorCodeNamespace.SERVICE, 0);
        }

        public int getLocalCode() {
            return 1;
        }

        public String getMessage() {
            return null;
        }
    }

    public Boolean call() {
        return "300001".equals(Rejection.DENIED.errorCode())
                && "SERVICE: DENIED".equals(Rejection.DENIED.errorMessage());
    }
}
