package com.cloud.framework.kernel.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class FrameworkErrorTest {

    @Test
    void shouldKeepSevenStableCodesAndStandardMessages() {
        assertThat(FrameworkError.values())
                .extracting(FrameworkError::name, FrameworkError::errorCode, FrameworkError::message)
                .containsExactly(
                        tuple("INTERNAL_ERROR", "100000", "Internal error"),
                        tuple("ILLEGAL_ARGUMENT", "100001", "Illegal argument"),
                        tuple("ILLEGAL_STATE", "100002", "Illegal state"),
                        tuple("DEPENDENCY_MISSING", "100003", "Missing dependency"),
                        tuple("CONFIGURATION_INVALID", "100004", "Invalid configuration"),
                        tuple("SERIALIZATION_FAILED", "100005", "Serialization failed"),
                        tuple("DESERIALIZATION_FAILED", "100006", "Deserialization failed")
                );
    }

    @Test
    void shouldKeepDiagnosticsAndCausesSeparateFromPublicMessages() {
        assertFactories(FrameworkError.INTERNAL_ERROR, FrameworkException::internalError,
                FrameworkException::internalError, FrameworkException::internalError);
        assertFactories(FrameworkError.ILLEGAL_ARGUMENT, FrameworkException::illegalArgument,
                FrameworkException::illegalArgument, FrameworkException::illegalArgument);
        assertFactories(FrameworkError.ILLEGAL_STATE, FrameworkException::illegalState,
                FrameworkException::illegalState, FrameworkException::illegalState);
        assertFactories(FrameworkError.DEPENDENCY_MISSING, FrameworkException::dependencyMissing,
                FrameworkException::dependencyMissing, FrameworkException::dependencyMissing);
        assertFactories(FrameworkError.CONFIGURATION_INVALID, FrameworkException::configurationInvalid,
                FrameworkException::configurationInvalid, FrameworkException::configurationInvalid);
        assertFactories(FrameworkError.SERIALIZATION_FAILED, FrameworkException::serializationFailed,
                FrameworkException::serializationFailed, FrameworkException::serializationFailed);
        assertFactories(FrameworkError.DESERIALIZATION_FAILED, FrameworkException::deserializationFailed,
                FrameworkException::deserializationFailed, FrameworkException::deserializationFailed);
    }

    private static void assertFactories(
            FrameworkError error,
            Supplier<FrameworkException> standard,
            Function<String, FrameworkException> diagnostic,
            BiFunction<String, Throwable, FrameworkException> caused
    ) {
        String publicMessage = "FRAMEWORK: " + error.message();
        String detail = "Internal diagnostic";
        Throwable cause = new IllegalStateException("Private cause");
        FrameworkException defaultFailure = standard.get();
        FrameworkException detailedFailure = diagnostic.apply(detail);
        FrameworkException wrappedFailure = caused.apply(detail, cause);
        assertThat(defaultFailure).hasMessage(publicMessage).hasNoCause();
        assertThat(detailedFailure).hasMessage(detail).hasNoCause();
        assertThat(wrappedFailure).hasMessage(detail).hasCause(cause);
        assertThat(List.of(defaultFailure, detailedFailure, wrappedFailure)).allSatisfy(failure -> {
            assertThat(failure.getError()).isSameAs(error);
            assertThat(failure.getErrorCode()).isEqualTo(error.errorCode());
            assertThat(failure.getErrorMessage()).isEqualTo(publicMessage);
        });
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
