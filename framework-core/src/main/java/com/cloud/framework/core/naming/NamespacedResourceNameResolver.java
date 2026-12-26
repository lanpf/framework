package com.cloud.framework.core.naming;

import com.cloud.framework.kernel.validation.Require;

/** 组合实现：在业务键段前注入 {@link Namespaced} 解析出的命名空间前缀。 */
public class NamespacedResourceNameResolver implements ResourceNameResolver {

    private final NamespaceResolver namespaceResolver;
    private final Namespaced namespaced;

    public NamespacedResourceNameResolver(NamespaceResolver namespaceResolver, Namespaced namespaced) {
        this.namespaceResolver = Require.notNull(namespaceResolver, "namespaceResolver must not be null");
        this.namespaced = Require.notNull(namespaced, "namespaced must not be null");
    }

    @Override
    public String resolve(String... names) {
        return namespaceResolver.resolve(namespaced)
                + delimiter()
                + String.join(delimiter(), normalize(names));
    }
}
