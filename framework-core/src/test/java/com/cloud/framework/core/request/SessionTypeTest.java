package com.cloud.framework.core.request;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SessionTypeTest {

    @Test
    void shouldDistinguishHostAndBrowserSessions() {
        assertThat(SessionType.values())
                .extracting(Enum::name)
                .containsExactly("HOST_SESSION", "BROWSER_SESSION");
    }
}
