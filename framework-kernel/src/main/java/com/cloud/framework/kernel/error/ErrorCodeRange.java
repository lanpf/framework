package com.cloud.framework.kernel.error;

import java.io.Serializable;
import java.util.Locale;

public interface ErrorCodeRange extends Serializable {
    int CODE_DIGITS = 6;
    int LOCAL_CODE_DIGITS = CODE_DIGITS / 2;
    int LOCAL_CODE_BASE = (int) Math.pow(10, LOCAL_CODE_DIGITS);
    int LOCAL_CODE_MIN = 0;
    int LOCAL_CODE_MAX = LOCAL_CODE_BASE - 1;

    default int min() {
        return getMin();
    }

    default int max() {
        return getMax();
    }

    int getMin();

    int getMax();

    default void assertContains(int code) {
        if (code < getMin() || code > getMax()) {
            throw FrameworkException.illegalArgument(
                    String.format("%d out of range [%d, %d]", code, getMin(), getMax())
            );
        }
    }

    default String format(int code) {
        assertContains(code);
        return String.format(Locale.ROOT, "%0" + CODE_DIGITS + "d", code);
    }

    static void assertLocalCode(int localCode) {
        if (localCode < LOCAL_CODE_MIN || localCode > LOCAL_CODE_MAX) {
            throw FrameworkException.illegalArgument(
                    String.format("%d out of local code range [%d, %d]",
                            localCode, LOCAL_CODE_MIN, LOCAL_CODE_MAX)
            );
        }
    }
}
