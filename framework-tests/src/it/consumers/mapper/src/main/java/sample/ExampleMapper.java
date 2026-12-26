package sample;

import com.cloud.framework.core.mapper.MapStructConfig;
import org.mapstruct.Mapper;

@Mapper(config = MapStructConfig.class)
public interface ExampleMapper {
    record Source(String name) {}
    record Target(String name) {}

    Target convert(Source source);
}
