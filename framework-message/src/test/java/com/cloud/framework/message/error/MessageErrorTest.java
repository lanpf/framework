package com.cloud.framework.message.error;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MessageErrorTest {

    @Test
    void shouldKeepPublishedErrorCodesStable() {
        assertThat(MessageError.PUBLISHER_CONFIRM_REQUIRED.getErrorCode()).isEqualTo("100400");
        assertThat(MessageError.PUBLISHER_CONFIRM_INTERRUPTED.getErrorCode()).isEqualTo("100401");
        assertThat(MessageError.PUBLISHER_CONFIRM_TIMEOUT.getErrorCode()).isEqualTo("100402");
        assertThat(MessageError.PUBLISHER_CONFIRM_FAILED.getErrorCode()).isEqualTo("100403");
        assertThat(MessageError.MESSAGE_RETURNED.getErrorCode()).isEqualTo("100404");
        assertThat(MessageError.PARTITION_KEY_MISSING.getErrorCode()).isEqualTo("100405");
        assertThat(MessageError.CONFIGURATION_INVALID.getErrorCode()).isEqualTo("100406");
        assertThat(MessageError.DESTINATION_NOT_CONFIGURED.getErrorCode()).isEqualTo("100407");
        assertThat(MessageError.DELAY_INVALID.getErrorCode()).isEqualTo("100408");
        assertThat(MessageError.DELAY_OUT_OF_RANGE.getErrorCode()).isEqualTo("100409");
    }
}
