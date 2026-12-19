package com.cloud.framework.kernel.error;

public class FrameworkException extends TechException {

    public FrameworkException(TechError error) {
        super(error);
    }

    public FrameworkException(TechError error, String message) {
        super(error, message);
    }

    public FrameworkException(TechError error, Throwable cause) {
        super(error, cause);
    }

    public FrameworkException(TechError error, String message, Throwable cause) {
        super(error, message, cause);
    }

    public static FrameworkException illegalArgument(String message) {
        return new FrameworkException(FrameworkError.ILLEGAL_ARGUMENT, message);
    }

    public static FrameworkException illegalArgument() {
        return new FrameworkException(FrameworkError.ILLEGAL_ARGUMENT);
    }

    public static FrameworkException illegalState(String message) {
        return new FrameworkException(FrameworkError.ILLEGAL_STATE, message);
    }

    public static FrameworkException illegalState() {
        return new FrameworkException(FrameworkError.ILLEGAL_STATE);
    }
}
