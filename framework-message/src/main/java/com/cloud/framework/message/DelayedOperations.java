package com.cloud.framework.message;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 通过启用方法校验的端口发送延迟消息。批量正文及每个元素都必须存在，不级联检查业务属性。
 * 实现须检查提取的延迟非空、非负且在支持范围内。消息头结果为 null 表示无自定义头。
 */
public interface DelayedOperations {
    default <T> void convertAndSend(
            @NotBlank String destination,
            @NotNull T payload,
            @NotNull Function<? super T, Duration> delaySupplier
    ) {
        convertAndSend(destination, payload, value -> null, delaySupplier);
    }

    <T> void convertAndSend(
            @NotBlank String destination,
            @NotNull T payload,
            @NotNull Function<? super T, Map<String, Object>> headersSupplier,
            @NotNull Function<? super T, Duration> delaySupplier
    );

    default <T> void convertAndSendBatch(
            @NotBlank String destination,
            @NotEmpty List<@NotNull T> payloads,
            @NotNull Function<? super T, Duration> delaySupplier
    ) {
        convertAndSendBatch(destination, payloads, value -> null, delaySupplier);
    }

    <T> void convertAndSendBatch(
            @NotBlank String destination,
            @NotEmpty List<@NotNull T> payloads,
            @NotNull Function<? super T, Map<String, Object>> headersSupplier,
            @NotNull Function<? super T, Duration> delaySupplier
    );
}
