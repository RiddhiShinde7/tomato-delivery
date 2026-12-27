package com.tomato.delay;

/** Why an order is late: the step that has run over by the most. */
public enum DelayReason {
    ON_TIME("the order is on time"),
    PAYMENT_PENDING("the payment has not been confirmed quickly"),
    RESTAURANT_SLOW_TO_ACCEPT("the restaurant took longer than usual to accept"),
    KITCHEN_SLOW("the kitchen needed longer than usual to cook"),
    WAITING_FOR_RIDER("it took longer than usual to find a free rider"),
    RIDER_SLOW_TO_PICK_UP("the rider took longer than usual to reach the restaurant"),
    RIDER_SLOW_TO_DELIVER("the trip to the customer is taking longer than usual");

    private final String description;

    DelayReason(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }
}
