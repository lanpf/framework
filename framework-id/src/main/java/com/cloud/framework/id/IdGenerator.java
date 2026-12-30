package com.cloud.framework.id;

@FunctionalInterface
public interface IdGenerator<T> {
    /** 实现须拒绝 null 或空白的发号空间名，返回非空标识。 */
    T nextId(String name);
}
