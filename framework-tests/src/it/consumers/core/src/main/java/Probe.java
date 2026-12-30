import com.cloud.framework.core.request.RequestError;
import com.cloud.framework.core.response.PageResult;
import com.cloud.framework.core.response.Result;
import com.cloud.framework.kernel.error.FrameworkError;
import com.cloud.framework.kernel.error.FrameworkException;
import com.cloud.framework.kernel.error.TechError;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    public Boolean call() {
        for (FrameworkError error : FrameworkError.values()) {
            verifyResponse(error);
        }
        for (RequestError error : RequestError.values()) {
            verifyResponse(error);
        }
        return "ok".equals(Result.success("ok").getData());
    }

    private static void verifyResponse(TechError error) {
        FrameworkException failure = new FrameworkException(error, "internal-only");
        var result = Result.failure(failure);
        var page = PageResult.failure(failure);
        if (!error.getErrorCode().equals(result.getCode()) || !error.getErrorCode().equals(page.getCode())
                || !error.getErrorMessage().equals(result.getMessage())
                || !error.getErrorMessage().equals(page.getMessage())
                || result.getData() != null || page.getData() != null || page.getTotal() != null) {
            throw new AssertionError("Unexpected public response for " + error.name());
        }
    }
}
