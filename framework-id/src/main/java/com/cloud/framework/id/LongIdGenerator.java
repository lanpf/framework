package com.cloud.framework.id;

import com.cloud.framework.kernel.validation.Require;

public interface LongIdGenerator extends IdGenerator<Long> {
    @Override
    Long nextId(String name);

    default long nextLongId(String name) {
        Long id = nextId(name);
        Require.state(id != null, "nextId must not return null");
        return id;
    }
}
