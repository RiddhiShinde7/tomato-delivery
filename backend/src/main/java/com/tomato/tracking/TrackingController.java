package com.tomato.tracking;

import com.tomato.auth.CurrentUser;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
public class TrackingController {

    private final TrackingService trackingService;
    private final TrackingGateway gateway;

    public TrackingController(TrackingService trackingService, TrackingGateway gateway) {
        this.trackingService = trackingService;
        this.gateway = gateway;
    }

    /**
     * A live stream of "status", "rider_assigned" and "location" events, each with the full
     * {@link TrackingUpdate}. The first arrives at once; the stream ends when the order does.
     */
    @GetMapping(path = "/api/orders/{id}/track", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter track(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        trackingService.checkCanTrack(CurrentUser.from(jwt), id);
        return gateway.subscribe(id);
    }
}
