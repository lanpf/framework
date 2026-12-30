package com.cloud.framework.message.integration;

import com.cloud.framework.message.integration.validation.SingleAggregateType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public interface IntegrationEventOutbox {

    /**
     * 按输入顺序追加同一聚合类型的事件，允许不同聚合 ID。实现方保证写入的事务边界。
     * 调用方须通过启用方法校验的受管端口追加事件。
     */
    void appendAll(@NotEmpty @SingleAggregateType List<@NotNull @Valid ? extends IntegrationEvent<?>> events);
}
