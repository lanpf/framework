package com.cloud.framework.core.request;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RequestErrorTest {

    @Test
    void shouldKeepPublishedErrorCodesStable() {
        assertThat(RequestError.REQUEST_INVALID.getErrorCode()).isEqualTo("100020");
        assertThat(RequestError.REQUEST_MALFORMED.getErrorCode()).isEqualTo("100021");
        assertThat(RequestError.REQUEST_REJECTED.getErrorCode()).isEqualTo("100022");
    }
}
