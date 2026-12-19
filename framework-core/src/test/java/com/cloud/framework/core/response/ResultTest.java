package com.cloud.framework.core.response;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cloud.framework.core.request.RequestError;
import com.cloud.framework.kernel.error.BaseException;
import com.cloud.framework.kernel.error.BizError;
import com.cloud.framework.kernel.error.BizException;
import com.cloud.framework.kernel.error.Error;
import com.cloud.framework.kernel.error.ErrorCodeNamespace;
import com.cloud.framework.kernel.error.ErrorCodePrefix;
import com.cloud.framework.kernel.error.FrameworkError;
import com.cloud.framework.kernel.error.FrameworkException;
import java.util.List;
import org.junit.jupiter.api.Test;

class ResultTest {

    @Test
    void shouldCreateSuccessResult() {
        Result<String> result = Result.success("ok");

        assertThat(result).isInstanceOf(BaseResult.class);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.code()).isEqualTo(BaseResult.DEFAULT_SUCCESS_CODE);
        assertThat(result.message()).isEqualTo(BaseResult.DEFAULT_SUCCESS_MESSAGE);
        assertThat(result.data()).isEqualTo("ok");
        assertThat(result.getCode()).isEqualTo(BaseResult.DEFAULT_SUCCESS_CODE);
        assertThat(result.getMessage()).isEqualTo(BaseResult.DEFAULT_SUCCESS_MESSAGE);
        assertThat(result.getData()).isEqualTo("ok");
    }

    @Test
    void shouldRejectFailureResultWithData() {
        assertThatThrownBy(() -> new Result<>("400001", "failed", "data"))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode());
    }

    @Test
    void shouldCreateSuccessPageResult() {
        PageResult<String> result = PageResult.success(List.of("a", "b"), 2L);

        assertThat(result).isInstanceOf(BaseResult.class);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.data()).containsExactly("a", "b");
        assertThat(result.total()).isEqualTo(2L);
        assertThat(result.getData()).containsExactly("a", "b");
        assertThat(result.getTotal()).isEqualTo(2L);
    }

    @Test
    void shouldCopyPageData() {
        List<String> data = new java.util.ArrayList<>(List.of("a"));

        PageResult<String> result = PageResult.success(data, 1L);
        data.add("b");

        assertThat(result.data()).containsExactly("a");
        assertThatThrownBy(() -> result.data().add("c"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRejectFailurePageResultWithData() {
        assertThatThrownBy(() -> new PageResult<>("400001", "failed", List.of("a"), 1L))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode());
    }

    @Test
    void shouldNormalizeNullSuccessPageDataToEmpty() {
        PageResult<String> result = PageResult.success(null, 0L);

        assertThat(result.data()).isEmpty();
        assertThat(result.total()).isEqualTo(0L);
    }

    @Test
    void shouldKeepNullDataOnFailurePageResult() {
        PageResult<String> result = PageResult.failure("400001", "failed");

        assertThat(result.data()).isNull();
        assertThat(result.isSuccess()).isFalse();
    }

    @Test
    void shouldPreserveOriginalErrorCodesAndMessagesInBothResponseTypes() {
        assertThat(Result.failure(RequestError.REQUEST_INVALID))
                .isEqualTo(Result.failure("100020", RequestError.REQUEST_INVALID.errorMessage()));
        assertThat(PageResult.failure(RequestError.REQUEST_INVALID))
                .isEqualTo(PageResult.failure("100020", RequestError.REQUEST_INVALID.errorMessage()));
    }

    @Test
    void shouldKeepTechnicalDiagnosticsOutOfBothResponseTypes() {
        Throwable cause = new IllegalStateException("connection closed");
        BaseException exception = new FrameworkException(RequestError.REQUEST_INVALID, "internal detail", cause);

        assertThat(exception).hasMessage("internal detail").hasCause(cause);
        assertThat(Result.failure(exception)).isEqualTo(Result.failure(RequestError.REQUEST_INVALID));
        assertThat(PageResult.failure(exception)).isEqualTo(PageResult.failure(RequestError.REQUEST_INVALID));
    }

    @Test
    void shouldReturnTheBusinessMessageWithOrWithoutACause() {
        Throwable cause = new IllegalStateException("internal detail");
        TestRejection rejection = new TestRejection(cause);
        String message = TestError.REJECTED.getErrorMessage();

        assertThat(rejection).hasMessage(message).hasCause(cause);
        assertThat(rejection.getErrorMessage()).isEqualTo(message);
        assertThat(rejection.getError()).isSameAs(TestError.REJECTED);
        assertThat(Result.failure(rejection)).isEqualTo(Result.failure("300101", message));
        assertThat(PageResult.failure(new TestRejection())).isEqualTo(PageResult.failure("300101", message));
    }

    @Test
    void shouldRejectMissingErrorOrExceptionInBothResponseTypes() {
        assertThatThrownBy(() -> Result.failure((Error) null))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001");
        assertThatThrownBy(() -> Result.failure((BaseException) null))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001");
        assertThatThrownBy(() -> PageResult.failure((Error) null))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001");
        assertThatThrownBy(() -> PageResult.failure((BaseException) null))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001");
    }

    private static final class TestRejection extends BizException {
        private TestRejection() {
            super(TestError.REJECTED);
        }

        private TestRejection(Throwable cause) {
            super(TestError.REJECTED, cause);
        }
    }

    private enum TestError implements BizError {
        REJECTED;

        @Override
        public ErrorCodePrefix getPrefix() {
            return new ErrorCodePrefix(ErrorCodeNamespace.BIZ, 0);
        }

        @Override
        public int getLocalCode() {
            return 101;
        }

        @Override
        public String getMessage() {
            return "订单已取消";
        }
    }
}
