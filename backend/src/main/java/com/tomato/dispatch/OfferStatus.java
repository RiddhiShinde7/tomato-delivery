package com.tomato.dispatch;

public enum OfferStatus {
    /** Waiting for the rider to answer. */
    PENDING,
    ACCEPTED,
    /** The rider did not answer in time. */
    EXPIRED,
    /** The order was cancelled while the rider was deciding. */
    WITHDRAWN
}
