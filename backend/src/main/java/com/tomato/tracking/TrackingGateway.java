package com.tomato.tracking;

import com.tomato.dispatch.RiderAssigned;
import com.tomato.location.RiderMoved;
import com.tomato.order.OrderStatusChanged;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pushes updates to everyone watching an order.
 *
 * <p>Listeners run on background threads (@Async), so a slow viewer never slows down a rider's ping
 * or a status change. They run after the change is committed, so viewers never see something that is
 * then rolled back.
 */
@Component
public class TrackingGateway {

    private static final long NO_TIMEOUT = 0L;

    private final Map<Long, OrderStream> streams = new ConcurrentHashMap<>();
    private final TrackingService trackingService;

    public TrackingGateway(TrackingService trackingService) {
        this.trackingService = trackingService;
    }

    public SseEmitter subscribe(Long orderId) {
        SseEmitter watcher = new SseEmitter(NO_TIMEOUT);
        // compute() is atomic, so the clean-up below can never drop a stream someone is joining.
        OrderStream stream = streams.compute(orderId, (id, existing) -> {
            OrderStream joined = existing == null ? new OrderStream() : existing;
            joined.add(watcher);
            return joined;
        });
        watcher.onCompletion(() -> stream.remove(watcher));
        watcher.onError(e -> stream.remove(watcher));
        stream.welcome(watcher, () -> trackingService.currentState(orderId));
        return watcher;
    }

    @Async
    @TransactionalEventListener
    public void onStatusChanged(OrderStatusChanged event) {
        broadcast(event.orderId(), "status");
    }

    @Async
    @TransactionalEventListener
    public void onRiderAssigned(RiderAssigned event) {
        broadcast(event.orderId(), "rider_assigned");
    }

    @Async
    @EventListener
    public void onRiderMoved(RiderMoved event) {
        // Only orders being watched are in memory, so most pings cost nothing here.
        streams.forEach((orderId, stream) -> {
            if (stream.isDeliveredBy(event.riderId())) {
                broadcast(orderId, "location");
            }
        });
    }

    /** Keeps proxies from closing quiet connections, and forgets viewers who left. */
    @Scheduled(fixedDelayString = "15s")
    public void heartbeat() {
        streams.values().forEach(OrderStream::sendHeartbeat);
        streams.keySet().forEach(orderId ->
                streams.computeIfPresent(orderId, (id, stream) -> stream.isEmpty() ? null : stream));
    }

    private void broadcast(Long orderId, String eventName) {
        OrderStream stream = streams.get(orderId);
        if (stream != null && !stream.isEmpty()) {
            stream.broadcast(eventName, () -> trackingService.currentState(orderId));
        }
    }
}
