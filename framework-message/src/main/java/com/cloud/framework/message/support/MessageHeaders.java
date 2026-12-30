package com.cloud.framework.message.support;

public final class MessageHeaders {
    private MessageHeaders() {
    }
    /** 二进制正文的传输属性，声明不会改变正文字节。 */
    public static final String CONTENT_TYPE = "content-type";
    public static final String CONTENT_ENCODING = "content-encoding";
    public static final String PREFIX = "x-";
    public static final String PARTITION_KEY = PREFIX + "partition-key";
}
