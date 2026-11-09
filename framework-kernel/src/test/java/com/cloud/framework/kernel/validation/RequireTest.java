package com.cloud.framework.kernel.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cloud.framework.kernel.error.BaseException;
import com.cloud.framework.kernel.error.Error;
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

    private static final Error TEST_ERROR = new Error() {

        @Override
        public String getErrorCode() {
            return "100001";
        }

        @Override
        public String getErrorMessage() {
            return "test error";
        }
    };

    private static final class TestException extends BaseException {

        private TestException(String message) {
            super(TEST_ERROR, message);
        }
    }

    @Test
    void shouldReturnNotBlankValue() {
        assertThat(Require.notBlank("abc", () -> new TestException("rejected"))).isEqualTo("abc");
    }

    @Test
    void shouldThrowWhenStringIsNullOrBlank() {
        assertThatThrownBy(() -> Require.notBlank(null, () -> new TestException("rejected")))
                .isInstanceOf(TestException.class);
        assertThatThrownBy(() -> Require.notBlank(" ", () -> new TestException("rejected")))
                .isInstanceOf(TestException.class);
    }

    @Test
    void shouldReturnNotNullValue() {
        Object value = new Object();

        assertThat(Require.notNull(value, () -> new TestException("rejected"))).isSameAs(value);
        assertThatThrownBy(() -> Require.notNull(null, () -> new TestException("rejected")))
                .isInstanceOf(TestException.class);
    }

    @Test
    void shouldReturnNotEmptyCollection() {
        assertThat(Require.notEmpty(List.of("a"), () -> new TestException("rejected"))).containsExactly("a");
        assertThatThrownBy(() -> Require.notEmpty(List.of(), () -> new TestException("rejected")))
                .isInstanceOf(TestException.class);
        assertThatThrownBy(() -> Require.notEmpty((List<?>) null, () -> new TestException("rejected")))
                .isInstanceOf(TestException.class);
    }

    @Test
    void shouldReturnNotEmptyMap() {
        assertThat(Require.notEmpty(Map.of("k", "v"), () -> new TestException("rejected"))).containsOnlyKeys("k");
        assertThatThrownBy(() -> Require.notEmpty(Map.of(), () -> new TestException("rejected")))
                .isInstanceOf(TestException.class);
        assertThatThrownBy(() -> Require.notEmpty((Map<?, ?>) null, () -> new TestException("rejected")))
                .isInstanceOf(TestException.class);
    }

    @Test
    void shouldReturnPositiveNumber() {
        assertThat(Require.positive(1, () -> new TestException("rejected"))).isEqualTo(1);
        assertThatThrownBy(() -> Require.positive(0, () -> new TestException("rejected")))
                .isInstanceOf(TestException.class);
        assertThatThrownBy(() -> Require.positive(-1, () -> new TestException("rejected")))
                .isInstanceOf(TestException.class);
        assertThatThrownBy(() -> Require.positive(null, () -> new TestException("rejected")))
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
        TestException failure = new TestException("rejected");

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
        TestException failure = new TestException("rejected");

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
        TestException failure = new TestException("rejected");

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
        FrameworkException failure = new FrameworkException(TEST_ERROR);

        assertThatThrownBy(() -> Require.state(false, () -> failure)).isSameAs(failure);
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
        TestException failure = new TestException("rejected");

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
                .hasMessage("keyMapper must not be null");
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
        TestException failure = new TestException("rejected");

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
