package com.cloud.framework.message.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.cloud.framework.kernel.error.FrameworkException;
import org.junit.jupiter.api.Test;

class MessageErrorTest {

    @Test
    void shouldReserveMessageCodesForConfirmationAndRoutingOutcomes() {
        assertThat(MessageError.values())
                .extracting(MessageError::name, MessageError::errorCode, MessageError::message)
                .containsExactly(
                        tuple("SEND_CONFIRMATION_INTERRUPTED", "100400", "Message send confirmation was interrupted"),
                        tuple("SEND_CONFIRMATION_TIMEOUT", "100401", "Message send confirmation timed out"),
                        tuple("SEND_CONFIRMATION_FAILED", "100402", "Message send confirmation failed"),
                        tuple("MESSAGE_UNROUTABLE", "100403", "Message could not be routed")
                );
    }

    @Test
    void shouldKeepTransportDetailsOutOfPublicMessages() {
        for (MessageError error : MessageError.values()) {
            FrameworkException failure = new FrameworkException(error, "Transport diagnostic");
            assertThat(failure.getErrorCode()).isEqualTo(error.errorCode());
            assertThat(failure.getErrorMessage()).isEqualTo("FRAMEWORK: " + error.message());
            assertThat(failure).hasMessage("Transport diagnostic");
        }
    }
}
