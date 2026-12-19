package com.cloud.framework.domain;

import lombok.Getter;

import java.util.Objects;

@Getter
public abstract class EntityId<T> {
    private final T value;

    protected EntityId(T value) {
        this.value = normalize(value);
        validate();
    }

    protected T normalize(T value) {
        return value;
    }

    /**
     * 校验规范化后的标识值。构造期间调用，只依赖标识值，不读取子类尚未初始化的字段。
     * 子类追加校验时应先调用 super.validate()。
     */
    protected void validate() {
        // 约束由具体领域定义。
    }

    public T value() {
        return getValue();
    }

    @Override
    public final boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || getClass() != other.getClass()) {
            return false;
        }
        EntityId<?> entityId = (EntityId<?>) other;
        return Objects.equals(value, entityId.value);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(value);
    }

    @Override
    public String toString() {
        return String.valueOf(value);
    }
}
