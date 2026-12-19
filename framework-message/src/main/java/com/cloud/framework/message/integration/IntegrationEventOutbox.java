package com.cloud.framework.message.integration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public interface IntegrationEventOutbox {

    /**
     * 按输入顺序追加同一聚合的事件。实现方负责核对聚合类型和 ID，并保证写入的事务边界。
     * 未开启方法校验时，在写入前调用 {@link IntegrationEventValidator#validateBatch}。
     */
    void appendAll(@NotEmpty List<@NotNull @Valid ? extends IntegrationEvent> events);
}
