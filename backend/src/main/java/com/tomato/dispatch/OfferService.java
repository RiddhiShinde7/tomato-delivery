package com.tomato.dispatch;

import com.tomato.common.ApiException;
import com.tomato.dispatch.OfferDtos.AcceptedOffer;
import com.tomato.dispatch.OfferDtos.OfferDetails;
import com.tomato.dispatch.OfferDtos.OfferDetailsList;
import com.tomato.dispatch.OfferDtos.OfferList;
import com.tomato.dispatch.OfferDtos.OfferSummary;
import com.tomato.order.Order;
import com.tomato.order.OrderRepository;
import com.tomato.restaurant.Restaurant;
import com.tomato.restaurant.RestaurantRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class OfferService {

    private final OfferRepository offers;
    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final ApplicationEventPublisher events;

    public OfferService(OfferRepository offers, OrderRepository orders, RestaurantRepository restaurants,
                        ApplicationEventPublisher events) {
        this.offers = offers;
        this.orders = orders;
        this.restaurants = restaurants;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public OfferList findOpenOffers(Long riderId) {
        return new OfferList(offers.findOpenOffers(riderId, Instant.now()).stream()
                .map(offer -> new OfferSummary(offer.getId(), offer.getOrderId()))
                .toList());
    }

    @Transactional(readOnly = true)
    public OfferDetailsList findOpenOfferDetails(Long riderId) {
        return new OfferDetailsList(offers.findOpenOffers(riderId, Instant.now()).stream()
                .map(this::toDetails)
                .toList());
    }

    private OfferDetails toDetails(Offer offer) {
        Order order = orders.findById(offer.getOrderId()).orElseThrow();
        Restaurant restaurant = restaurants.findById(order.getRestaurantId()).orElseThrow();
        return new OfferDetails(offer.getId(), order.getId(), restaurant.getName(), restaurant.getLocation(),
                order.getDropoff(), order.getTotal(), offer.getExpiresAt());
    }

    /** Accepting the same offer twice is fine, so riders can safely retry on a bad connection. */
    @Transactional
    public AcceptedOffer accept(Long riderId, Long offerId) {
        Long orderId = offers.findOrderId(offerId, riderId)
                .orElseThrow(() -> ApiException.notFound("Offer " + offerId + " does not exist"));

        // Read the offer only after locking the order, so its status cannot change under us.
        Order order = orders.findByIdForUpdate(orderId).orElseThrow();
        Offer offer = offers.findById(offerId).orElseThrow();

        if (offer.getStatus() != OfferStatus.ACCEPTED) {
            checkStillOpen(offer);
            offer.setStatus(OfferStatus.ACCEPTED);
            order.assignRider(riderId);
            events.publishEvent(new RiderAssigned(orderId));
        }
        return new AcceptedOffer(offerId, orderId, offer.getStatus());
    }

    private void checkStillOpen(Offer offer) {
        if (offer.getStatus() == OfferStatus.WITHDRAWN) {
            throw ApiException.conflict("OFFER_WITHDRAWN", "The order was cancelled");
        }
        if (!offer.isPending() || offer.isPastDeadline()) {
            throw ApiException.conflict("OFFER_EXPIRED", "The time to accept this offer has passed");
        }
    }
}
