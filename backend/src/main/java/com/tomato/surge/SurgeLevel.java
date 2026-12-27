package com.tomato.surge;

import java.time.Duration;

/** How short of riders an area is, and what we do about it. */
public enum SurgeLevel {
    NORMAL(1, Duration.ZERO),
    /** More orders are waiting than there are free riders. */
    BUSY(1.5, Duration.ofMinutes(5)),
    /** More than twice as many orders are waiting as there are free riders. */
    SURGE(2, Duration.ofMinutes(10));

    /** One or two waiting orders are just bad luck, not a surge. */
    private static final int MIN_WAITING = 3;

    private final double reach;
    private final Duration extraWait;

    SurgeLevel(double reach, Duration extraWait) {
        this.reach = reach;
        this.extraWait = extraWait;
    }

    public static SurgeLevel of(long waitingOrders, long freeRiders) {
        if (waitingOrders < MIN_WAITING || waitingOrders <= freeRiders) {
            return NORMAL;
        }
        return waitingOrders <= 2 * freeRiders ? BUSY : SURGE;
    }

    /** How much further than usual to look for riders, and for orders to batch together. */
    public double reach() {
        return reach;
    }

    /** The extra time it takes to find a rider, added to ETAs. */
    public Duration extraWait() {
        return extraWait;
    }
}
