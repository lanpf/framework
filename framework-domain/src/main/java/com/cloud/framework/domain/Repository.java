package com.cloud.framework.domain;

import com.cloud.framework.kernel.validation.Require;

import java.util.Optional;

public interface Repository<T extends AggregateRoot<ID>, ID extends EntityId<?>> {
    ID nextId();

    void save(T aggregate);

    /** 未找到时返回 Optional.empty()，不得返回 null。 */
    Optional<T> findById(ID id);

    default boolean existsById(ID id) {
        Optional<T> result = findById(Require.notNull(id, "id must not be null"));
        Require.state(result != null, "findById must not return null");
        return result.isPresent();
    }
}
