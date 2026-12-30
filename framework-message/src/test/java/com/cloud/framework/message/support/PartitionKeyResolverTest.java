package com.cloud.framework.message.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cloud.framework.kernel.error.FrameworkException;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PartitionKeyResolverTest {

    @Test
    void shouldResolvePartitionKeyFromHeaders() {
        assertThat(PartitionKeyResolver.resolve(Map.of(MessageHeaders.PARTITION_KEY, "order-1001")))
                .isEqualTo("order-1001");
    }

    @Test
    void shouldRejectHeadersWithoutPartitionKey() {
        assertThatThrownBy(() -> PartitionKeyResolver.resolve(Map.of("other", "value")))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001")
                .hasFieldOrPropertyWithValue("errorMessage", "FRAMEWORK: Illegal argument")
                .hasMessage(MessageHeaders.PARTITION_KEY + " is required");
    }

    @Test
    void shouldRejectExplicitNullHeader() {
        Map<String, Object> headers = Collections.singletonMap(MessageHeaders.PARTITION_KEY, null);
        assertThatThrownBy(() -> PartitionKeyResolver.resolve(headers))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001")
                .hasMessage("x-partition-key is required");
    }

    @Test
    void shouldRejectNullPartitionArgument() {
        assertThatThrownBy(() -> PartitionKeyResolver.resolve(null))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001")
                .hasFieldOrPropertyWithValue("errorMessage", "FRAMEWORK: Illegal argument")
                .hasMessage("partition key is required");
    }

    @Test
    void shouldPassThroughPlainPartitionArgument() {
        assertThat(PartitionKeyResolver.resolve("order-1001")).isEqualTo("order-1001");
    }
}
