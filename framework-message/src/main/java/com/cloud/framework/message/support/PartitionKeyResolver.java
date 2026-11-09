package com.cloud.framework.message.support;

import com.cloud.framework.kernel.error.FrameworkException;
import com.cloud.framework.kernel.validation.Require;
import com.cloud.framework.message.error.MessageError;

import java.util.Map;

public final class PartitionKeyResolver {

    public static Object resolve(Object partitionArg) {
        if (partitionArg instanceof Map<?, ?> map) {
            return Require.notNull(map.get(MessageHeaders.PARTITION_KEY),
                    () -> new FrameworkException(
                            MessageError.PARTITION_KEY_MISSING, MessageHeaders.PARTITION_KEY + " is required"
                    ));
        }
        return Require.notNull(partitionArg,
                () -> new FrameworkException(MessageError.PARTITION_KEY_MISSING, "partition key is required"));
    }

    private PartitionKeyResolver() {
    }
}
