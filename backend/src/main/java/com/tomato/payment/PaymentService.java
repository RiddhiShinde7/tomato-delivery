package com.tomato.payment;

import com.tomato.common.ApiException;
import com.tomato.order.Order;
import com.tomato.order.OrderRepository;
import com.tomato.order.OrderStatus;
import com.tomato.payment.PaymentDtos.PaymentData;
import com.tomato.payment.PaymentDtos.PaymentEvent;
import com.tomato.payment.PaymentDtos.Result;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    private final OrderRepository orders;
    private final PaymentEventRepository events;

    public PaymentService(OrderRepository orders, PaymentEventRepository events) {
        this.orders = orders;
        this.events = events;
    }

    @Transactional
    public Result process(PaymentEvent event) {
        if (!event.type().equals(PaymentDtos.PAYMENT_SUCCEEDED)) {
            return Result.IGNORED;
        }
        PaymentData payment = event.data();

        // Locking the order first makes simultaneous copies of an event wait for each other.
        Order order = orders.findByIdForUpdate(payment.orderId())
                .orElseThrow(() -> ApiException.notFound("Order " + payment.orderId() + " does not exist"));
        if (events.existsById(event.id())) {
            return Result.DUPLICATE;
        }
        if (payment.amount().compareTo(order.getTotal()) != 0) {
            throw ApiException.badRequest("AMOUNT_MISMATCH", "The amount paid does not match the order total");
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw ApiException.conflict("ORDER_CANCELLED", "The order was cancelled before it was paid");
        }
        events.save(new PaymentEventRecord(event.id(), order.getId(), payment.amount()));
        order.markPaid();
        return Result.PROCESSED;
    }
}
