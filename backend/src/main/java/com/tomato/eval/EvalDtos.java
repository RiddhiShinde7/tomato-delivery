package com.tomato.eval;

import com.tomato.common.GeoPoint;
import com.tomato.rider.Rider;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Request and response bodies for the eval hook. The shapes are fixed by the brief. */
public final class EvalDtos {

    private EvalDtos() {
    }

    public record CreateActorsRequest(
            @Min(0) @Max(1000) Integer riders,
            @Min(0) @Max(1000) Integer restaurants,
            @Min(0) @Max(1000) Integer customers,
            @NotNull @Valid GeoPoint near,
            @Min(1) @Max(10) Integer riderCapacity) {

        /** Fills in defaults for anything left out of the JSON. */
        public CreateActorsRequest {
            riders = riders == null ? 0 : riders;
            restaurants = restaurants == null ? 0 : restaurants;
            customers = customers == null ? 0 : customers;
            riderCapacity = riderCapacity == null ? Rider.DEFAULT_CAPACITY : riderCapacity;
        }
    }

    public record CreateActorsResponse(
            List<RiderActor> riders,
            List<Actor> restaurants,
            List<Actor> customers) {
    }

    public record RiderActor(Long id, String token, int capacity) {
    }

    public record Actor(Long id, String token) {
    }
}
