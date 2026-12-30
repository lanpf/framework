package com.cloud.framework.message.support;

/** 直接调用的分区算法。实现先检查分区数为正，再解析非空分区键，返回从零开始的分区号。 */
@FunctionalInterface
public interface MessageQueueSelector {
    Integer select(Integer partitions, Object partitionArg);
}
