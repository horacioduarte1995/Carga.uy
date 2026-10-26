package uy.carga.business;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WeighingPollerBeanTest {

    @Test
    void withoutValueItAsksEveryFiveMinutes() {
        assertEquals(Duration.ofMinutes(5), WeighingPollerBean.interval(null));
        assertEquals(Duration.ofMinutes(5), WeighingPollerBean.interval(" "));
    }

    @Test
    void theIntervalIsInSeconds() {
        assertEquals(Duration.ofSeconds(15), WeighingPollerBean.interval("15"));
    }

    @Test
    void anInvalidIntervalStopsTheDeployment() {
        assertThrows(IllegalStateException.class, () -> WeighingPollerBean.interval("0"));
        assertThrows(IllegalStateException.class, () -> WeighingPollerBean.interval("5m"));
    }
}
