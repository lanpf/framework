package com.cloud.framework.lock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cloud.framework.kernel.error.FrameworkException;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class LockContextTest {

    @Test
    void shouldAcceptOnlyWaitTimesRepresentableInNanoseconds() {
        Duration maximum = Duration.ofNanos(Long.MAX_VALUE);
        assertThat(new LockContext(maximum, "order").waitTime().toNanos()).isEqualTo(Long.MAX_VALUE);
        assertThatThrownBy(() -> new LockContext(maximum.plusNanos(1), "order"))
                .isInstanceOf(FrameworkException.class)
                .hasFieldOrPropertyWithValue("errorCode", "100001");
    }

    @Test
    void shouldExposeWaitTimeAndLockNames() {
        LockContext context = new LockContext(Duration.ofSeconds(3), "order", "1001");

        assertThat(context.waitTime()).isEqualTo(Duration.ofSeconds(3));
        assertThat(context.lockNames()).containsExactly("order", "1001");
    }

    @Test
    void shouldIsolateLockNamesOnConstructionAndThroughBothAccessors() {
        String[] names = {"order", "1001"};
        LockContext context = new LockContext(names);
        names[0] = "changed";
        context.lockNames()[1] = "changed";
        context.getLockNames()[0] = "changed";

        assertThat(context.getWaitTime()).isEqualTo(context.waitTime());
        assertThat(context.getLockNames()).containsExactly("order", "1001");
        assertThat(context.lockNames()).containsExactly("order", "1001");
    }

    @Test
    void shouldDefaultWaitTimeToZero() {
        assertThat(new LockContext("order").waitTime()).isEqualTo(Duration.ZERO);
    }

    @Test
    void shouldRejectNullWaitTime() {
        assertThatThrownBy(() -> new LockContext((Duration) null, "order"))
                .isInstanceOf(FrameworkException.class)
                .hasMessage("waitTime must not be null");
    }

    @Test
    void shouldRejectNegativeWaitTime() {
        assertThatThrownBy(() -> new LockContext(Duration.ofSeconds(-1), "order"))
                .isInstanceOf(FrameworkException.class)
                .hasMessage("waitTime must not be negative");
    }

    @Test
    void shouldRejectEmptyLockNames() {
        assertThatThrownBy(LockContext::new)
                .isInstanceOf(FrameworkException.class)
                .hasMessage("lockNames must not be empty");
    }

    @Test
    void shouldRejectNullLockNames() {
        assertThatThrownBy(() -> new LockContext((String[]) null))
                .isInstanceOf(FrameworkException.class)
                .hasMessage("lockNames must not be empty");
    }

    @Test
    void shouldRejectBlankLockName() {
        assertThatThrownBy(() -> new LockContext("order", null))
                .isInstanceOf(FrameworkException.class)
                .hasMessage("lockNames must not contain blank name");
        assertThatThrownBy(() -> new LockContext("order", " "))
                .isInstanceOf(FrameworkException.class)
                .hasMessage("lockNames must not contain blank name");
    }
}
