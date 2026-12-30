package com.cloud.framework.core.naming;

/** 解析 {@link Namespaced} 载体的命名空间前缀。 */
@FunctionalInterface
public interface NamespaceResolver {

    /** 载体必须非空。载体的命名空间值可为空，回退策略由实现定义，最终前缀必须非空白。 */
    String resolve(Namespaced namespaced);
}
