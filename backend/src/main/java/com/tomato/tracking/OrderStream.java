package com.tomato.tracking;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/** Everyone currently watching one order. */
class OrderStream {

    private final List<SseEmitter> watchers = new CopyOnWriteArrayList<>();
    private volatile Long riderId;

    void add(SseEmitter watcher) {
        watchers.add(watcher);
    }

    void remove(SseEmitter watcher) {
        watchers.remove(watcher);
    }

    boolean isEmpty() {
        return watchers.isEmpty();
    }

    boolean isDeliveredBy(Long rider) {
        return rider.equals(riderId);
    }

    /** Sends the current state to one new watcher. */
    synchronized void welcome(SseEmitter watcher, Supplier<TrackingUpdate> readState) {
        TrackingUpdate update = readState.get();
        riderId = update.riderId();
        if (!send(watcher, "status", update) || update.orderFinished()) {
            watchers.remove(watcher);
        }
    }

    /** Reading and sending happen together under the lock, so an older state never arrives last. */
    synchronized void broadcast(String eventName, Supplier<TrackingUpdate> readState) {
        TrackingUpdate update = readState.get();
        riderId = update.riderId();
        watchers.removeIf(watcher -> !send(watcher, eventName, update) || update.orderFinished());
    }

    synchronized void sendHeartbeat() {
        watchers.removeIf(watcher -> {
            try {
                watcher.send(SseEmitter.event().comment("keep-alive"));
                return false;
            } catch (IOException | IllegalStateException e) {
                return true;
            }
        });
    }

    /** @return false if the watcher has disconnected */
    private boolean send(SseEmitter watcher, String eventName, TrackingUpdate update) {
        try {
            watcher.send(SseEmitter.event().name(eventName).data(update));
            if (update.orderFinished()) {
                watcher.complete();
            }
            return true;
        } catch (IOException | IllegalStateException e) {
            return false;
        }
    }
}
