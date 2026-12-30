package com.cloud.framework.kernel.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cloud.framework.kernel.error.BaseException;
import com.cloud.framework.kernel.error.BizError;
import com.cloud.framework.kernel.error.BizException;
import com.cloud.framework.kernel.error.ErrorCodeNamespace;
import com.cloud.framework.kernel.error.ErrorCodePrefix;
import com.cloud.framework.kernel.error.FrameworkError;
import com.cloud.framework.kernel.error.FrameworkException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class RequireTest {

    private enum TestError implements BizError {
        REJECTED;

        @Override
        public ErrorCodePrefix getPrefix() {
            return new ErrorCodePrefix(ErrorCodeNamespace.SERVICE, 0);
        }

        @Override
        public int getLocalCode() {
            return 100;
        }

        @Override
        public String getMessage() {
            return "操作被拒绝";
        }
    }

    private static final class TestException extends BizException {

        private TestException() {
            super(TestError.REJECTED);
        }
    }

    @Test
    void shouldReturnNotBlankValue() {
        assertThat(Require.notBlank("abc", TestException::new)).isEqualTo("abc");
    }

    @Test
    void shouldThrowWhenStringIsNullOrBlank() {
        assertThatThrownBy(() -> Require.notBlank(null, TestException::new))
                .isInstanceOf(TestException.class);
        assertThatThrownBy(() -> Require.notBlank(" ", TestException::new))
                .isInstanceOf(TestException.class);
    }

    @Test
    void shouldReturnNotNullValue() {
        Object value = new Object();

        assertThat(Require.notNull(value, TestException::new)).isSameAs(value);
        assertThatThrownBy(() -> Require.notNull(null, TestException::new))
                .isInstanceOf(TestException.class);
    }

    @Test
    void shouldReturnNotEmptyCollection() {
        assertThat(Require.notEmpty(List.of("a"), TestException::new)).containsExactly("a");
        assertThatThrownBy(() -> Require.notEmpty(List.of(), TestException::new))
                .isInstanceOf(TestException.class);
        assertThatThrownBy(() -> Require.notEmpty((List<?>) null, TestException::new))
                .isInstanceOf(TestException.class);
    }

    @Test
    void shouldReturnNotEmptyMap() {
        assertThat(Require.notEmpty(Map.of("k", "v"), TestException::new)).containsOnlyKeys("k");
        assertThatThrownBy(() -> Require.notEmpty(Map.of(), TestException::new))
                .isInstanceOf(TestException.class);
        assertThatThrownBy(() -> Require.notEmpty((Map<?, ?>) null, TestException::new))
                .isInstanceOf(TestException.class);
    }

    @Test
    void shouldReturnPositiveNumber() {
        assertThat(Require.positive(1, TestException::new)).isEqualTo(1);
        assertThatThrownBy(() -> Require.positive(0, TestException::new))
                .isInstanceOf(TestException.class);
        assertThatThrownBy(() -> Require.positive(-1, TestException::new))
                .isInstanceOf(TestException.class);
        assertThatThrownBy(() -> Require.positive(null, TestException::new))
                .isInstanceOf(TestException.class);
    }

    @Test
    void shouldReturnOriginalContainersWithoutNullElements() {
        List<String> values = List.of("a", "b");
        Map<String, String> entries = Map.of("k", "v");
        Supplier<BaseException> unexpectedFailure = () -> {
            throw new AssertionError("Exception supplier must remain lazy for valid input");
        };

        assertThat(Require.noNulls(values)).isSameAs(values);
        assertThat(Require.noNulls(entries)).isSameAs(entries);
        assertThat(Require.noNulls(values, unexpectedFailure)).isSameAs(values);
        assertThat(Require.noNulls(entries, unexpectedFailure)).isSameAs(entries);
        assertThat(Require.noNulls(List.of(), unexpectedFailure)).isEmpty();
        assertThat(Require.noNulls(Map.of(), unexpectedFailure)).isEmpty();
    }

    @Test
    void shouldRejectNullContainersWithIllegalArgumentError() {
        assertThatThrownBy(() -> Require.noNulls((List<?>) null))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode());
        assertThatThrownBy(() -> Require.noNulls((Map<?, ?>) null))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode());
    }

    @Test
    void shouldRejectNullElementsKeysAndValuesWithIllegalArgumentError() {
        assertThatThrownBy(() -> Require.noNulls(Arrays.asList("a", null)))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode());
        assertThatThrownBy(() -> Require.noNulls(Collections.singletonMap(null, "v")))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode());
        assertThatThrownBy(() -> Require.noNulls(Collections.singletonMap("k", null)))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode());
    }

    @Test
    void shouldIndexDistinctValuesInEncounterOrder() {
        Supplier<BaseException> unexpectedFailure = () -> {
            throw new AssertionError("Exception supplier must remain lazy for distinct values");
        };

        assertThat(Require.noDuplicates(List.of("b", "a"), unexpectedFailure)).containsExactly("b", "a");
        assertThat(Require.noDuplicates(List.<String>of(), unexpectedFailure)).isEmpty();
    }

    @Test
    void shouldUseSuppliedExceptionForNullContainersAndElements() {
        TestException failure = new TestException();

        assertThatThrownBy(() -> Require.noNulls((List<?>) null, () -> failure)).isSameAs(failure);
        assertThatThrownBy(() -> Require.noNulls(Arrays.asList("a", null), () -> failure)).isSameAs(failure);
        assertThatThrownBy(() -> Require.noNulls((Map<?, ?>) null, () -> failure)).isSameAs(failure);
        assertThatThrownBy(() -> Require.noNulls(Collections.singletonMap(null, "v"), () -> failure))
                .isSameAs(failure);
        assertThatThrownBy(() -> Require.noNulls(Collections.singletonMap("k", null), () -> failure))
                .isSameAs(failure);
    }

    @Test
    void shouldRejectDuplicateValuesWithDefaultOrSuppliedException() {
        TestException failure = new TestException();

        assertThatThrownBy(() -> Require.noDuplicates(List.of("a", "a")))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode());
        assertThatThrownBy(() -> Require.noDuplicates(List.of("a", "a"), () -> failure)).isSameAs(failure);
    }

    @Test
    void shouldIndexDistinctKeysInEncounterOrder() {
        Supplier<BaseException> unexpectedFailure = () -> {
            throw new AssertionError("Exception supplier must remain lazy for distinct keys");
        };
        Map<Integer, String> indexed = Require.noDuplicates(List.of("bb", "a"), String::length, unexpectedFailure);

        assertThat(indexed.keySet()).containsExactly(2, 1);
        assertThat(indexed).containsEntry(2, "bb").containsEntry(1, "a");
        assertThat(Require.noDuplicates(List.<String>of(), String::length, unexpectedFailure)).isEmpty();
    }

    @Test
    void shouldRejectDuplicateKeysWithDefaultOrSuppliedException() {
        TestException failure = new TestException();

        assertThatThrownBy(() -> Require.noDuplicates(List.of("a", "b"), String::length))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode());
        assertThatThrownBy(() -> Require.noDuplicates(List.of("a", "b"), String::length, () -> failure))
                .isSameAs(failure);
    }

    @Test
    void shouldRejectNullInputElementsAndDerivedKeysBeforeDuplicateChecks() {
        assertThatThrownBy(() -> Require.noDuplicates((List<String>) null)).isInstanceOf(FrameworkException.class);
        assertThatThrownBy(() -> Require.noDuplicates(Arrays.asList("a", null))).isInstanceOf(FrameworkException.class);
        assertThatThrownBy(() -> Require.noDuplicates((List<String>) null, String::length))
                .isInstanceOf(FrameworkException.class);
        assertThatThrownBy(() -> Require.noDuplicates(Arrays.asList("a", null), String::length))
                .isInstanceOf(FrameworkException.class);
        Set<String> absentKeys = Collections.singleton("a");
        assertThatThrownBy(() -> Require.noDuplicates(absentKeys, value -> (String) null))
                .isInstanceOf(FrameworkException.class);
    }

    @Test
    void shouldReturnSatisfiedValueWithoutCreatingException() {
        String value = "accepted";
        Supplier<BaseException> unexpectedFailure = () -> {
            throw new AssertionError("Valid input must not create an exception");
        };

        assertThat(Require.satisfies(value, v -> !v.isEmpty())).isSameAs(value);
        assertThat(Require.satisfies(value, v -> !v.isEmpty(), "rejected")).isSameAs(value);
        assertThat(Require.satisfies(value, v -> !v.isEmpty(), unexpectedFailure)).isSameAs(value);
    }

    @Test
    void shouldAcceptValidStateWithoutCreatingException() {
        Supplier<FrameworkException> unexpectedFailure = () -> {
            throw new AssertionError("Valid state must not create an exception");
        };

        Require.state(true, "repository must be open");
        Require.state(true, unexpectedFailure);
    }

    @Test
    void shouldRejectInvalidStateWithIllegalStateError() {
        assertThatThrownBy(() -> Require.state(false, "repository must be open"))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_STATE.errorCode())
                .hasMessage("repository must be open");
    }

    @Test
    void shouldUseSuppliedFrameworkExceptionForInvalidState() {
        FrameworkException failure = new FrameworkException(FrameworkError.ILLEGAL_STATE);

        assertThatThrownBy(() -> Require.state(false, () -> failure)).isSameAs(failure);
    }

    @Test
    void shouldClassifyMissingDependenciesAndInvalidSettingsOnlyOnFailure() {
        Object provider = new Object();
        Supplier<FrameworkException> missing = () -> FrameworkException.dependencyMissing("Clock bean is missing");
        assertThat(Require.notNull(provider, missing)).isSameAs(provider);
        assertThatThrownBy(() -> Require.notNull(null, missing))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100003")
                .hasMessage("Clock bean is missing");
        assertThatThrownBy(() -> Require.state(false,
                () -> FrameworkException.configurationInvalid("Timeout must be positive")))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100004")
                .hasMessage("Timeout must be positive");
    }

    @Test
    void shouldRejectNullExceptionReturnedForInvalidState() {
        assertThatThrownBy(() -> Require.state(false, () -> null))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode())
                .hasMessage("error supplier must not return null");
    }

    @Test
    void shouldRejectNullExceptionsReturnedForInvalidArguments() {
        Supplier<BaseException> error = () -> null;

        assertThatThrownBy(() -> Require.notNull(null, error))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001")
                .hasMessage("error supplier must not return null");
        assertThatThrownBy(() -> Require.noDuplicates(List.of("a", "a"), error))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001")
                .hasMessage("error supplier must not return null");
        assertThatThrownBy(() -> Require.noDuplicates(List.of("a", "b"), String::length, error))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001")
                .hasMessage("error supplier must not return null");
    }

    @Test
    void shouldRejectNullAndUnsatisfiedValuesWithSuppliedException() {
        TestException failure = new TestException();

        assertThatThrownBy(() -> Require.satisfies((String) null, v -> {
            throw new AssertionError("A null value must not reach the predicate");
        }, () -> failure)).isSameAs(failure);
        assertThatThrownBy(() -> Require.satisfies("", v -> !v.isEmpty(), () -> failure)).isSameAs(failure);
        assertThatThrownBy(() -> Require.satisfies("", v -> !v.isEmpty()))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode());
    }

    @Test
    void shouldRejectNullCallbacksWithFrameworkException() {
        assertThatThrownBy(() -> Require.satisfies("value", null))
                .isInstanceOf(FrameworkException.class)
                .hasMessage("condition must not be null");
        assertThatThrownBy(() -> Require.satisfies("value", value -> true, (Supplier<BaseException>) null))
                .isInstanceOf(FrameworkException.class)
                .hasMessage("error supplier must not be null");
        assertThatThrownBy(() -> Require.noDuplicates(
                List.of("value"),
                (Function<String, String>) null
        ))
                .isInstanceOf(FrameworkException.class)
                .hasMessage("key mapper must not be null");
        assertThatThrownBy(() -> Require.state(true, (Supplier<FrameworkException>) null))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode())
                .hasMessage("error supplier must not be null");
    }

    @Test
    void shouldKeepExplicitDiagnosticsForInvalidValues() {
        assertThatThrownBy(() -> Require.satisfies("", v -> !v.isEmpty(), "value rejected"))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode())
                .hasMessage("value rejected");
        assertThatThrownBy(() -> Require.notNull(null, "value required")).hasMessage("value required");
        assertThatThrownBy(() -> Require.notBlank(" ", "text required")).hasMessage("text required");
        assertThatThrownBy(() -> Require.positive(0, "positive required")).hasMessage("positive required");
        assertThatThrownBy(() -> Require.notEmpty(List.of(), "collection required"))
                .hasMessage("collection required");
        assertThatThrownBy(() -> Require.notEmpty(Map.of(), "map required")).hasMessage("map required");
        assertThatThrownBy(() -> Require.noNulls(Arrays.asList("a", null), "element required"))
                .hasMessage("element required");
        assertThatThrownBy(() -> Require.noNulls(Collections.singletonMap("k", null), "entry required"))
                .hasMessage("entry required");
        assertThatThrownBy(() -> Require.noDuplicates(List.of("a", "a"), "duplicate value"))
                .hasMessage("duplicate value");
        assertThatThrownBy(() -> Require.noDuplicates(List.of("a", "b"), String::length, "duplicate key"))
                .hasMessage("duplicate key");
    }

    @Test
    void shouldAcceptPositiveFractionsAndNumbersBeyondLongRange() {
        BigDecimal fraction = new BigDecimal("0.0001");
        BigInteger large = new BigInteger("18446744073709551616");

        assertThat(Require.positive(fraction)).isSameAs(fraction);
        assertThat(Require.positive(large)).isSameAs(large);
        assertThat(Require.positive(Double.MIN_VALUE)).isEqualTo(Double.MIN_VALUE);
    }

    @Test
    void shouldRejectNonPositiveAndNonFiniteNumbers() {
        for (Number value : List.of(0, -1, new BigDecimal("-0.0001"), Double.NaN,
                Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertThatThrownBy(() -> Require.positive(value))
                    .isInstanceOf(FrameworkException.class)
                    .hasFieldOrPropertyWithValue("errorCode", FrameworkError.ILLEGAL_ARGUMENT.errorCode());
        }
    }

    @Test
    void shouldUseDuplicateCheckSupplierForInvalidInputAndDerivedKeys() {
        TestException failure = new TestException();

        assertThatThrownBy(() -> Require.noDuplicates((List<String>) null, () -> failure)).isSameAs(failure);
        assertThatThrownBy(() -> Require.noDuplicates(Arrays.asList("a", null), () -> failure))
                .isSameAs(failure);
        assertThatThrownBy(() -> Require.noDuplicates((List<String>) null, String::length, () -> failure))
                .isSameAs(failure);
        assertThatThrownBy(() -> Require.noDuplicates(Arrays.asList("a", null), String::length, () -> failure))
                .isSameAs(failure);
        assertThatThrownBy(() -> Require.noDuplicates(List.of("a"), value -> (String) null, () -> failure))
                .isSameAs(failure);
    }
}
