package com.tomato.dispatch;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OfferRepository extends JpaRepository<Offer, Long> {

    @Query("select o from Offer o where o.riderId = :riderId and o.status = PENDING and o.expiresAt > :now order by o.id")
    List<Offer> findOpenOffers(Long riderId, Instant now);

    @Query("select o.orderId from Offer o where o.id = :offerId and o.riderId = :riderId")
    Optional<Long> findOrderId(Long offerId, Long riderId);

    /** The offer that is pending or accepted. The database allows at most one per order. */
    @Query("select o from Offer o where o.orderId = :orderId and o.status in (PENDING, ACCEPTED)")
    Optional<Offer> findLiveOffer(Long orderId);

    /** One entry per past offer, so a rider asked twice appears twice. */
    @Query("select o.riderId from Offer o where o.orderId = :orderId")
    List<Long> findRidersAlreadyAsked(Long orderId);
}
