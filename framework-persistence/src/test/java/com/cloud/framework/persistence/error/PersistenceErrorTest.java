package com.cloud.framework.persistence.error;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PersistenceErrorTest {

    @Test
    void shouldKeepPublishedErrorCodesStable() {
        assertThat(PersistenceError.UNSUPPORTED_DATABASE.getErrorCode()).isEqualTo("100600");
    }
}
