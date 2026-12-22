package com.cloud.framework.kernel.error;

/** 业务拒绝使用错误定义的消息，不接受调用点自定义文本。 */
public abstract non-sealed class BizException extends BaseException {

    protected BizException(BizError error) {
        super(error);
    }

    protected BizException(BizError error, Throwable cause) {
        super(error, cause);
    }

    @Override
    public final String getErrorMessage() {
        return super.getMessage();
    }
}
