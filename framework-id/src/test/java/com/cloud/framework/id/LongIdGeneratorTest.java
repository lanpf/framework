package com.cloud.framework.id;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cloud.framework.kernel.error.FrameworkException;
import org.junit.jupiter.api.Test;

class LongIdGeneratorTest {

    @Test
    void shouldDelegateNextLongIdToNextId() {
        LongIdGenerator generator = name -> 42L;

        assertThat(generator.nextId("order")).isEqualTo(42L);
        assertThat(generator.nextLongId("order")).isEqualTo(42L);
    }

    @Test
    void shouldRejectMissingNamesBeforeDelegating() {
        LongIdGenerator generator = name -> {
            throw new AssertionError("Invalid names must not reach the generator");
        };
        for (String name : new String[]{null, "", " "}) {
            assertThatThrownBy(() -> generator.nextLongId(name))
                    .isInstanceOf(FrameworkException.class)
                    .hasFieldOrPropertyWithValue("errorCode", "100001");
        }
    }

    @Test
    void shouldRejectNullGeneratedIdAsIllegalState() {
        LongIdGenerator generator = name -> null;

        assertThatThrownBy(() -> generator.nextLongId("order"))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100002");
    }
}
