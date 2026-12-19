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
     * 写入失败时抛出异常。记录的 outcome 描述被审计调用的结果，写入失败不改变该结果。
     *
     * @param record 操作结束时生成的审计记录
     */
    void record(R record);
}
