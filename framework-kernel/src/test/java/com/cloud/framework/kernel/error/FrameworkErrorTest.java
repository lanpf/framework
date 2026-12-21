package com.cloud.framework.kernel.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class FrameworkErrorTest {

    @Test
    void shouldFormatCommonErrorCodeWithFixedSixDigits() {
        assertThat(FrameworkError.ILLEGAL_ARGUMENT.errorCode()).isEqualTo("100001");
        assertThat(FrameworkError.ILLEGAL_ARGUMENT.errorMessage()).isEqualTo("FRAMEWORK: Illegal argument");
        assertThat(FrameworkError.ILLEGAL_STATE.errorCode()).isEqualTo("100002");
        assertThat(FrameworkError.ILLEGAL_STATE.errorMessage()).isEqualTo("FRAMEWORK: Illegal state");
    }

    @Test
    void shouldExposeEnglishDefaultMessagesForEveryFrameworkError() {
        for (FrameworkError error : FrameworkError.values()) {
            assertThat(error.message()).as(error.name()).matches("(?=.*[A-Za-z])[\\x20-\\x7E]+");
            assertThat(error.errorMessage()).isEqualTo("FRAMEWORK: " + error.message());
            FrameworkException exception = new FrameworkException(error);
            assertThat(exception.getErrorCode()).isEqualTo(error.errorCode());
            assertThat(exception).hasMessage(error.errorMessage());
        }
    }

    @Test
    void shouldExposeDefaultTechnicalExceptionFactories() {
        assertThat(FrameworkException.illegalArgument())
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode())
                .hasMessage(FrameworkError.ILLEGAL_ARGUMENT.errorMessage());
        assertThat(FrameworkException.illegalState())
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_STATE.errorCode())
                .hasMessage(FrameworkError.ILLEGAL_STATE.errorMessage());
    }

    @Test
    void shouldKeepExplicitTechnicalDiagnosticsWithoutChangingErrorCodes() {
        FrameworkException exception = FrameworkException.illegalArgument("repository must not be null");
        assertThat(exception.getErrorCode()).isEqualTo(FrameworkError.ILLEGAL_ARGUMENT.errorCode());
        assertThat(exception.getError()).isSameAs(FrameworkError.ILLEGAL_ARGUMENT);
        assertThat(exception.getErrorMessage()).isEqualTo(FrameworkError.ILLEGAL_ARGUMENT.errorMessage());
        assertThat(exception).hasMessage("repository must not be null");
        assertThat(FrameworkException.illegalState("repository is closed"))
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_STATE.errorCode())
                .hasMessage("repository is closed");
    }

    @Test
    void shouldPermitOnlyTechnicalAndBusinessBranches() {
        assertThat(BaseError.class.getPermittedSubclasses())
                .containsExactlyInAnyOrder(TechError.class, BizError.class);
        assertThat(BaseException.class.getPermittedSubclasses())
                .containsExactlyInAnyOrder(TechException.class, BizException.class);
    }

    @Test
    void shouldKeepCapturedCodeAndUsePublicMessageForTechnicalErrors() {
        AtomicInteger localCode = new AtomicInteger(20);
        TechError error = new TechError() {
            @Override
            public String name() {
                return "REQUEST_INVALID";
            }

            @Override
            public ErrorCodePrefix getPrefix() {
                return new ErrorCodePrefix(ErrorCodeNamespace.FRAMEWORK, 0);
            }

            @Override
            public int getLocalCode() {
                return localCode.get();
            }

            @Override
            public String getMessage() {
                return "Request validation failed";
            }
        };
        Throwable cause = new IllegalStateException("broken");
        TechException exception = new FrameworkException(error, "internal detail", cause);
        localCode.set(22);

        assertThat(exception.getErrorCode()).isEqualTo("100020");
        assertThat(exception.getError()).isSameAs(error);
        assertThat(exception.getErrorMessage()).isEqualTo(error.getErrorMessage());
        assertThat(exception).hasMessage("internal detail").hasCause(cause);
    }

    @Test
    void shouldRejectMissingErrorWithoutThrowingNullPointerException() {
        assertThatThrownBy(() -> new FrameworkException((TechError) null))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode())
                .hasMessage("error must not be null");
        assertThatThrownBy(() -> new FrameworkException(null, new IllegalStateException()))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001")
                .hasMessage("error must not be null");
    }

    @Test
    void shouldKeepCauseAndErrorCodeWhenWrappingAnException() {
        Throwable cause = new IllegalStateException("broken");
        FrameworkException exception = new FrameworkException(FrameworkError.ILLEGAL_STATE, cause);

        assertThat(exception).hasCause(cause).hasMessage(FrameworkError.ILLEGAL_STATE.errorMessage());
        assertThat(exception.getErrorCode()).isEqualTo("100002");
    }

    @Test
    void shouldFormatErrorCodesWithAsciiDigitsUnderAnyLocale() {
        Locale previous = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.Category.FORMAT, Locale.forLanguageTag("ar-EG"));
            assertThat(FrameworkError.INTERNAL_ERROR.errorCode()).isEqualTo("100000");
            assertThat(FrameworkException.illegalArgument().getErrorCode()).isEqualTo("100001");
        } finally {
            Locale.setDefault(Locale.Category.FORMAT, previous);
        }
    }

    @Test
    void shouldRejectMissingPrefixNamespace() {
        assertThatThrownBy(() -> new ErrorCodePrefix(null, 0))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001")
                .hasMessage("namespace must not be null");
    }

    @Test
    void shouldExposeNonOverlappingNamespaceRanges() {
        assertThat(ErrorCodeNamespace.FRAMEWORK.min()).isEqualTo(100000);
        assertThat(ErrorCodeNamespace.FRAMEWORK.max()).isEqualTo(199999);
        assertThat(ErrorCodeNamespace.EDGE.min()).isEqualTo(200000);
        assertThat(ErrorCodeNamespace.EDGE.max()).isEqualTo(299999);
        assertThat(ErrorCodeNamespace.SERVICE.min()).isEqualTo(300000);
        assertThat(ErrorCodeNamespace.SERVICE.max()).isEqualTo(899999);
    }

    @Test
    void shouldRejectInvalidLocalCode() {
        assertThatThrownBy(() -> ErrorCodeRange.assertLocalCode(-1))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode());
        assertThatThrownBy(() -> ErrorCodeRange.assertLocalCode(1000))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode());
    }
}
