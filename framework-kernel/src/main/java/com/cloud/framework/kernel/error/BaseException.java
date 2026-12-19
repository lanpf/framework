package com.cloud.framework.kernel.error;

public abstract sealed class BaseException extends RuntimeException permits TechException, BizException {
    private final Error error;
    private final String errorCode;

    protected BaseException(Error error, String message) {
        super(message);
        this.error = requireError(error);
        this.errorCode = this.error.errorCode();
    }

    protected BaseException(Error error) {
        this(error, requireError(error).errorMessage());
    }

    protected BaseException(Error error, String message, Throwable cause) {
        super(message, cause);
        this.error = requireError(error);
        this.errorCode = this.error.errorCode();
    }

    protected BaseException(Error error, Throwable cause) {
        this(error, requireError(error).errorMessage(), cause);
    }

    public String getErrorCode() {
        return this.errorCode;
    }

    /** 对外响应消息，由技术异常和业务异常分别定义。 */
    public abstract String getErrorMessage();

    public Error getError() {
        return this.error;
    }

    private static Error requireError(Error error) {
        if (error == null) {
            throw FrameworkException.illegalArgument("error must not be null");
        }
        return error;
    }
}
