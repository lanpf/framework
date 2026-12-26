import java.util.concurrent.Callable;
import org.springframework.stereotype.Component;
import sample.ExampleMapper;
import sample.ExampleMapperImpl;

public class Probe implements Callable<Boolean> {
    public Boolean call() {
        ExampleMapper mapper = new ExampleMapperImpl();
        return mapper.getClass().isAnnotationPresent(Component.class)
                && "sample".equals(mapper.convert(new ExampleMapper.Source("sample")).name());
    }
}
