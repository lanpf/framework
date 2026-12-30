package com.cloud.framework.message.error;

import com.cloud.framework.kernel.error.ErrorCodeNamespace;
import com.cloud.framework.kernel.error.ErrorCodePrefix;
import com.cloud.framework.kernel.error.ErrorCodeRange;
import com.cloud.framework.kernel.error.TechError;

public enum MessageError implements TechError {
    SEND_CONFIRMATION_INTERRUPTED(400, "Message send confirmation was interrupted"),
    SEND_CONFIRMATION_TIMEOUT(401, "Message send confirmation timed out"),
    SEND_CONFIRMATION_FAILED(402, "Message send confirmation failed"),
    MESSAGE_UNROUTABLE(403, "Message could not be routed");

    private static final ErrorCodePrefix PREFIX = new ErrorCodePrefix(ErrorCodeNamespace.FRAMEWORK, 0);

    private final int localCode;
    private final String message;

    MessageError(int localCode, String message) {
        ErrorCodeRange.assertLocalCode(localCode);
        this.localCode = localCode;
        this.message = message;
    }

    @Override
    public ErrorCodePrefix getPrefix() {
        return PREFIX;
    }

    @Override
    public int getLocalCode() {
        return localCode;
    }

    @Override
    public String getMessage() {
        return message;
    }
}
