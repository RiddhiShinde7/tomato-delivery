package com.tomato.support;

import com.tomato.delay.DelayReport;
import com.tomato.tracking.TrackingUpdate;

/**
 * Everything support may say about an order, read from the database.
 *
 * @param cancellation null unless the order was cancelled
 */
public record OrderFacts(TrackingUpdate tracking, DelayReport delay, Cancellation cancellation) {
}
