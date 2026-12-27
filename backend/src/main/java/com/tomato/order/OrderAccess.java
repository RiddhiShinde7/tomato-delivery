package com.tomato.order;

import com.tomato.auth.CurrentUser;
import com.tomato.common.ApiException;
import org.springframework.stereotype.Component;

/** Decides who may see an order and who may change its status. */
@Component
public class OrderAccess {

    public void checkCanView(CurrentUser user, Order order) {
        boolean allowed = switch (user.role()) {
            case CUSTOMER -> user.id().equals(order.getCustomerId());
            case RESTAURANT -> user.id().equals(order.getRestaurantId());
            case RIDER -> user.id().equals(order.getRiderId());
            case ADMIN -> true;
        };
        if (!allowed) {
            throw ApiException.forbidden("This order does not belong to you");
        }
    }

    /** Assumes the user can already view the order. */
    public void checkCanMoveTo(CurrentUser user, Order order, OrderStatus next) {
        boolean allowed = switch (user.role()) {
            // Customers can only cancel, and only before the restaurant starts cooking.
            case CUSTOMER -> next == OrderStatus.CANCELLED && order.getStatus() == OrderStatus.PLACED;
            // Restaurants run the kitchen, and can cancel until the food is ready.
            case RESTAURANT -> next == OrderStatus.ACCEPTED || next == OrderStatus.READY
                    || (next == OrderStatus.CANCELLED && order.getStatus() != OrderStatus.READY);
            case RIDER -> next == OrderStatus.PICKED_UP || next == OrderStatus.DELIVERED;
            case ADMIN -> true;
        };
        if (!allowed) {
            throw ApiException.forbidden("Your role cannot move this order from " + order.getStatus() + " to " + next);
        }
    }
}
