package com.cloud.framework.core.naming;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cloud.framework.kernel.error.FrameworkException;
import org.junit.jupiter.api.Test;

class NamespacedResourceNameResolverTest {

    @Test
    void shouldRejectInvalidResolvedPrefixesButAllowFallbackForMissingNamespace() {
        Namespaced carrier = () -> null;
        for (String prefix : new String[]{null, "", " "}) {
            ResourceNameResolver resolver = new NamespacedResourceNameResolver(ignored -> prefix, carrier);
            assertThatThrownBy(() -> resolver.resolve("key"))
                    .isInstanceOf(FrameworkException.class)
                    .hasFieldOrPropertyWithValue("errorCode", "100002");
        }
        assertThat(new NamespacedResourceNameResolver(ignored -> "fallback", carrier).resolve("key"))
                .isEqualTo("fallback:key");
    }

    private final NamespacedResourceNameResolver resolver = new NamespacedResourceNameResolver(
            Namespaced::getNamespace,
            () -> "order-service"
    );

    @Test
    void shouldPrefixNamespaceBeforeBusinessKey() {
        assertThat(resolver.resolve("lock", "1001")).isEqualTo("order-service:lock:1001");
    }

    @Test
    void shouldSkipBlankBusinessSegments() {
        assertThat(resolver.resolve(null, " ", "1001")).isEqualTo("order-service:1001");
    }

    @Test
    void shouldExposeDelimiterThroughContract() {
        assertThat(resolver.delimiter()).isEqualTo(ResourceNameResolver.DELIMITER);
    }

    @Test
    void shouldRejectMissingCarrierAtConstructionEvenWhenResolverIgnoresIt() {
        assertThatThrownBy(() -> new NamespacedResourceNameResolver(ignored -> "shared", null))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001");
    }

    @Test
    void shouldRejectMissingNamespaceResolverAtConstruction() {
        assertThatThrownBy(() -> new NamespacedResourceNameResolver(null, () -> "order-service"))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001");
    }
}
