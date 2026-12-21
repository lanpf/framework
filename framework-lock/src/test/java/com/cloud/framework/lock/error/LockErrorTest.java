package com.cloud.framework.lock.error;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LockErrorTest {

    @Test
    void shouldKeepPublishedErrorCodesStable() {
        assertThat(LockError.CONFIGURATION_INVALID.getErrorCode()).isEqualTo("100300");
    }
}
