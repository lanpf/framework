import com.cloud.framework.kernel.error.BizError;
import com.cloud.framework.kernel.error.ErrorCodeNamespace;
import com.cloud.framework.kernel.error.ErrorCodePrefix;
import com.cloud.framework.kernel.error.FrameworkError;
import com.cloud.framework.kernel.error.FrameworkException;
import com.cloud.framework.kernel.validation.Require;
import java.util.concurrent.Callable;

public class Probe implements Callable<Boolean> {
    enum Rejection implements BizError {
        DENIED;

        public ErrorCodePrefix getPrefix() {
            return new ErrorCodePrefix(ErrorCodeNamespace.SERVICE, 0);
        }

        public int getLocalCode() {
            return 0;
        }

        public String getMessage() {
            return null;
        }
    }

    public Boolean call() {
        return "300000".equals(Rejection.DENIED.errorCode())
                && "SERVICE: DENIED".equals(Rejection.DENIED.errorMessage())
                && FrameworkError.values().length == 7
                && "100000".equals(FrameworkException.internalError().getErrorCode())
                && "100001".equals(FrameworkException.illegalArgument().getErrorCode())
                && "100002".equals(FrameworkException.illegalState().getErrorCode())
                && "100004".equals(FrameworkException.configurationInvalid().getErrorCode())
                && "100005".equals(FrameworkException.serializationFailed().getErrorCode())
                && "100006".equals(FrameworkException.deserializationFailed().getErrorCode())
                && missingDependencyPreservesDiagnostics();
    }

    private boolean missingDependencyPreservesDiagnostics() {
        Throwable cause = new IllegalStateException("Provider unavailable");
        try {
            Require.notNull(null, () -> FrameworkException.dependencyMissing("Clock bean is missing", cause));
            return false;
        } catch (FrameworkException failure) {
            return failure.getError() == FrameworkError.DEPENDENCY_MISSING
                    && "100003".equals(failure.getErrorCode())
                    && "FRAMEWORK: Missing dependency".equals(failure.getErrorMessage())
                    && "Clock bean is missing".equals(failure.getMessage())
                    && failure.getCause() == cause;
        }
    }
}
