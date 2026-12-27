package com.tomato.surge;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class SurgeLevelTest {

    @ParameterizedTest(name = "{0} waiting and {1} free riders is {2}")
    @CsvSource({
            "0, 0, NORMAL",
            "2, 0, NORMAL", // too few to call it a surge
            "3, 0, SURGE",
            "3, 3, NORMAL",
            "4, 3, BUSY",
            "6, 3, BUSY",
            "7, 3, SURGE",
            "50, 100, NORMAL",
    })
    void comparesWaitingOrdersWithFreeRiders(long waiting, long free, SurgeLevel expected) {
        assertThat(SurgeLevel.of(waiting, free)).isEqualTo(expected);
    }

    @Test
    void theWorseItGetsTheFurtherWeLookAndTheLongerWeSayItTakes() {
        assertThat(SurgeLevel.NORMAL.reach()).isEqualTo(1);
        assertThat(SurgeLevel.NORMAL.extraWait()).isZero();
        assertThat(SurgeLevel.BUSY.reach()).isBetween(SurgeLevel.NORMAL.reach(), SurgeLevel.SURGE.reach());
        assertThat(SurgeLevel.BUSY.extraWait()).isLessThan(SurgeLevel.SURGE.extraWait());
    }
}
