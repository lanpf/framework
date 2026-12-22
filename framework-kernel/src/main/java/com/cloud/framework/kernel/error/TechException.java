package com.cloud.framework.kernel.error;

/** 技术异常保留内部诊断，对外仅提供错误契约的标准消息。 */
public abstract non-sealed class TechException extends BaseException {

    protected TechException(TechError error) {
        super(error);
    }

    protected TechException(TechError error, String message) {
        super(error, message);
    }

    protected TechException(TechError error, Throwable cause) {
        super(error, cause);
    }

    protected TechException(TechError error, String message, Throwable cause) {
        super(error, message, cause);
    }

    @Override
    public final String getErrorMessage() {
        return super.getError().getErrorMessage();
    }
}
