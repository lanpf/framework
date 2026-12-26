package com.cloud.framework.audit;

/**
 * 写入审计记录。
 *
 * @param <R> 写入器接收的审计记录类型
 */
@FunctionalInterface
public interface AuditRecorder<R extends AuditRecord> {

    /**
     * 通过受控审计通道逐条写入，不采样或静默丢弃。正常返回表示已按实现约定确认写入，
     * 写入失败时抛出异常。记录的 outcome 描述方法的执行结果。
     * 参与共同提交时，正常返回确认本次写入，最终生效以应用的一致性边界为准。
     * 写入器通过 {@link AuditRecord#policy()} 获取策略。应用须隔离尽力审计故障，并为强制审计验证业务变更与记录的原子性。
     *
     * @param record 操作结束时生成的审计记录
     */
    void record(R record);
}
