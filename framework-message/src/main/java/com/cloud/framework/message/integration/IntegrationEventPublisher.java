package com.cloud.framework.message.integration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public interface IntegrationEventPublisher {
    /** 无方法校验时，适配器在发送前调用 {@link IntegrationEventValidator#validate}。 */
    void publish(@NotNull @Valid IntegrationEvent event);

    /** 整批校验通过后按输入顺序发布。发布异常直接传播，已发送的事件不会回滚。 */
    default void publishAll(@NotEmpty List<@NotNull @Valid ? extends IntegrationEvent> events) {
        IntegrationEventValidator.validateBatch(events);
        events.forEach(this::publish);
    }
}
