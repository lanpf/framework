package com.cloud.framework.message.integration;

import com.cloud.framework.message.integration.validation.SingleAggregateType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public interface IntegrationEventPublisher {
    /** 通过启用方法校验的受管端口发布事件。 */
    void publish(@NotNull @Valid IntegrationEvent<?> event);

    /** 同一聚合类型的事件可使用不同聚合 ID。整批校验通过后按输入顺序发布。发布异常直接传播，已发送的事件不会回滚。 */
    default void publishAll(@NotEmpty @SingleAggregateType List<@NotNull @Valid ? extends IntegrationEvent<?>> events) {
        events.forEach(this::publish);
    }
}
