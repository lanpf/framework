package com.cloud.framework.message;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 分区发送。单条发送正常返回表示已获得中间件发送确认，批量发送须全部确认后返回。
 * 仅提交到客户端缓冲区不算成功。拒绝、无法路由、超时或结果未知时抛出异常，
 * 等待中断时恢复线程中断标记。确认不表示消费完成，批量失败可能已部分发送。
 * 通过方法校验检查目的地、来源、批量元素和提取函数。实现另行检查提取结果。
 * 每个输入位置的三个提取函数各至多调用一次，参数均为同一原始来源。
 * 正文和分区参数必须非空，消息头结果为 null 表示无自定义头。
 */
public interface PartitionedOperations {
    default <T> void convertAndSend(
            @NotBlank String destination,
            @NotNull T source,
            @NotNull Function<? super T, ?> partitionArgSupplier
    ) {
        convertAndSend(destination, source, Function.identity(), value -> null, partitionArgSupplier);
    }

    default <T> void convertAndSend(
            @NotBlank String destination,
            @NotNull T source,
            @NotNull Function<? super T, Map<String, Object>> headersSupplier,
            @NotNull Function<? super T, ?> partitionArgSupplier
    ) {
        convertAndSend(destination, source, Function.identity(), headersSupplier, partitionArgSupplier);
    }

    <T> void convertAndSend(
            @NotBlank String destination,
            @NotNull T source,
            @NotNull Function<? super T, ?> payloadSupplier,
            @NotNull Function<? super T, Map<String, Object>> headersSupplier,
            @NotNull Function<? super T, ?> partitionArgSupplier
    );

    default <T> void convertAndSendBatch(
            @NotBlank String destination,
            @NotEmpty List<@NotNull T> sources,
            @NotNull Function<? super T, ?> partitionArgSupplier
    ) {
        convertAndSendBatch(destination, sources, Function.identity(), value -> null, partitionArgSupplier);
    }

    default <T> void convertAndSendBatch(
            @NotBlank String destination,
            @NotEmpty List<@NotNull T> sources,
            @NotNull Function<? super T, Map<String, Object>> headersSupplier,
            @NotNull Function<? super T, ?> partitionArgSupplier
    ) {
        convertAndSendBatch(destination, sources, Function.identity(), headersSupplier, partitionArgSupplier);
    }

    /** 首次发送前完成整批提取、检查、路由及可预先完成的转换。准备失败时整批不发送。 */
    <T> void convertAndSendBatch(
            @NotBlank String destination,
            @NotEmpty List<@NotNull T> sources,
            @NotNull Function<? super T, ?> payloadSupplier,
            @NotNull Function<? super T, Map<String, Object>> headersSupplier,
            @NotNull Function<? super T, ?> partitionArgSupplier
    );
}
