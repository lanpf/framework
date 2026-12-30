package com.cloud.framework.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cloud.framework.kernel.error.FrameworkException;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class RepositoryTest {

    private static final class Id extends EntityId<Long> {
        Id(long value) {
            super(value);
        }
    }

    private record Store(Function<Id, Optional<AggregateRoot<Id>>> lookup)
            implements Repository<AggregateRoot<Id>, Id> {
        @Override
        public Id nextId() {
            throw new UnsupportedOperationException();
        }

        @Override
        public void save(AggregateRoot<Id> aggregate) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<AggregateRoot<Id>> findById(Id id) {
            return lookup.apply(id);
        }
    }

    @Test
    void shouldDistinguishAbsentAndPresentAggregates() {
        Id id = new Id(1);
        assertThat(new Store(key -> Optional.empty()).existsById(id)).isFalse();
        assertThat(new Store(key -> Optional.of(() -> key)).existsById(id)).isTrue();
    }

    @Test
    void shouldRejectMissingIdBeforeLookupAndNullResultAfterLookup() {
        Store store = new Store(key -> {
            throw new AssertionError("Invalid id must not reach lookup");
        });
        assertThatThrownBy(() -> store.existsById(null))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001");
        assertThatThrownBy(() -> new Store(key -> null).existsById(new Id(1)))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100002");
    }
}
