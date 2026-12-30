package com.cloud.framework.message.support;

import com.cloud.framework.kernel.validation.Require;

import java.util.Map;

public final class PartitionKeyResolver {

    public static Object resolve(Object partitionArg) {
        if (partitionArg instanceof Map<?, ?> map) {
            return Require.notNull(map.get(MessageHeaders.PARTITION_KEY), MessageHeaders.PARTITION_KEY + " is required");
        }
        return Require.notNull(partitionArg, "partition key is required");
    }

    private PartitionKeyResolver() {
    }
}
