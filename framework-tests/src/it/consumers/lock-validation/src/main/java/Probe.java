import com.cloud.framework.lock.DefaultLockExecutor;
import com.cloud.framework.lock.LockContext;
import com.cloud.framework.lock.LockExecutor;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.executable.ExecutableValidator;
import java.lang.reflect.Method;
import java.util.concurrent.Callable;
import java.util.concurrent.locks.ReentrantLock;
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator;

public class Probe implements Callable<Boolean> {
    public Boolean call() throws NoSuchMethodException {
        DefaultLockExecutor executor = new DefaultLockExecutor(keys -> new ReentrantLock());
        Method method = LockExecutor.class.getMethod("execute", LockContext.class, Callable.class);
        try (ValidatorFactory factory = Validation.byDefaultProvider().configure()
                .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory()) {
            ExecutableValidator validator = factory.getValidator().forExecutables();
            Object[] invalid = {new LockContext("key"), null};
            return validator.validateParameters(executor, method, invalid).size() == 1;
        }
    }
}
