package com.tomato.location;

import com.tomato.auth.CurrentUser;
import com.tomato.common.ApiException;
import com.tomato.common.GeoPoint;
import jakarta.validation.Valid;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LocationController {

    private final LocationStore locations;
    private final ApplicationEventPublisher events;

    public LocationController(LocationStore locations, ApplicationEventPublisher events) {
        this.locations = locations;
        this.events = events;
    }

    /** Riders call this every 5 seconds. It also marks them as online. */
    @PostMapping("/api/riders/{id}/location")
    @PreAuthorize("hasRole('RIDER')")
    public GeoPoint update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                           @Valid @RequestBody GeoPoint position) {
        if (!CurrentUser.from(jwt).id().equals(id)) {
            throw ApiException.forbidden("You can only update your own location");
        }
        locations.save(id, position);
        events.publishEvent(new RiderMoved(id));
        return position;
    }
}
