package com.tomato.dispatch;

import com.tomato.common.GeoPoint;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Response bodies for the offer endpoints. The shape of the list is fixed by the brief. */
public final class OfferDtos {

    private OfferDtos() {
    }

    public record OfferList(List<OfferSummary> offers) {
    }

    public record OfferSummary(Long offerId, Long orderId) {
    }

    /** What a rider needs to decide. Separate from the list above, whose shape must not change. */
    public record OfferDetails(Long offerId, Long orderId, String restaurantName, GeoPoint pickup, GeoPoint dropoff,
                               BigDecimal total, Instant expiresAt) {
    }

    public record OfferDetailsList(List<OfferDetails> offers) {
    }

    public record AcceptedOffer(Long offerId, Long orderId, OfferStatus status) {
    }
}
