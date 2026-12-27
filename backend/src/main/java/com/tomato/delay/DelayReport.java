package com.tomato.delay;

/** @param minutesLate how far over the usual times the order is, across all its steps */
public record DelayReport(DelayReason reason, long minutesLate) {
}
