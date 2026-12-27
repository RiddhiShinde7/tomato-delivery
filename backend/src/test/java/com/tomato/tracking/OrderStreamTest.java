package com.tomato.tracking;

import com.tomato.order.OrderStatus;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class OrderStreamTest {

    private final OrderStream stream = new OrderStream();
    private final SseEmitter viewer = mock(SseEmitter.class);

    @Test
    void everyViewerGetsEveryUpdate() throws IOException {
        SseEmitter second = mock(SseEmitter.class);
        stream.add(viewer);
        stream.add(second);

        stream.broadcast("status", () -> update(OrderStatus.READY, 7L));

        verify(viewer, times(1)).send(any(SseEmitter.SseEventBuilder.class));
        verify(second, times(1)).send(any(SseEmitter.SseEventBuilder.class));
        assertThat(stream.isDeliveredBy(7L)).isTrue();
        assertThat(stream.isDeliveredBy(8L)).isFalse();
    }

    @Test
    void aViewerWhoLeftIsForgottenAndDoesNotAffectTheOthers() throws IOException {
        SseEmitter gone = mock(SseEmitter.class);
        doThrow(new IOException("connection closed")).when(gone).send(any(SseEmitter.SseEventBuilder.class));
        stream.add(gone);
        stream.add(viewer);

        stream.broadcast("location", () -> update(OrderStatus.PICKED_UP, 7L));
        stream.broadcast("location", () -> update(OrderStatus.PICKED_UP, 7L));

        verify(gone, times(1)).send(any(SseEmitter.SseEventBuilder.class));
        verify(viewer, times(2)).send(any(SseEmitter.SseEventBuilder.class));
    }

    @Test
    void heartbeatsAlsoFindViewersWhoLeft() throws IOException {
        doThrow(new IOException("connection closed")).when(viewer).send(any(SseEmitter.SseEventBuilder.class));
        stream.add(viewer);
        stream.sendHeartbeat();
        assertThat(stream.isEmpty()).isTrue();
    }

    @Test
    void theStreamEndsWithTheOrder() {
        stream.add(viewer);
        stream.broadcast("status", () -> update(OrderStatus.PICKED_UP, 7L));
        verify(viewer, never()).complete();

        stream.broadcast("status", () -> update(OrderStatus.DELIVERED, 7L));

        verify(viewer).complete();
        assertThat(stream.isEmpty()).isTrue();
    }

    @Test
    void someoneWhoStartsWatchingAFinishedOrderGetsOneAnswer() throws IOException {
        stream.add(viewer);
        stream.welcome(viewer, () -> update(OrderStatus.CANCELLED, null));

        verify(viewer).send(any(SseEmitter.SseEventBuilder.class));
        verify(viewer).complete();
        assertThat(stream.isEmpty()).isTrue();
    }

    private TrackingUpdate update(OrderStatus status, Long riderId) {
        return new TrackingUpdate(1L, status, riderId, null, null, null, Instant.now());
    }
}
