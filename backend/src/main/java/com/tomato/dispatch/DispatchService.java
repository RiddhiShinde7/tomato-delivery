package com.tomato.dispatch;

import com.tomato.config.AppProperties;
import com.tomato.location.LocationStore;
import com.tomato.order.Order;
import com.tomato.order.OrderRepository;
import com.tomato.order.OrderStatus;
import com.tomato.order.OrderStatusChanged;
import com.tomato.restaurant.Restaurant;
import com.tomato.restaurant.RestaurantRepository;
import com.tomato.rider.RiderRepository;
import com.tomato.surge.SurgeMonitor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Finds a rider for each READY order.
 *
 * <p>Everything that touches an order's offers locks the order row first (here, in
 * {@link OfferService} and when its status changes). So for any one order, expiring, accepting and
 * cancelling happen one at a time.
 */
@Service
public class DispatchService {

    private final DispatchQueue queue;
    private final OrderRepository orders;
    private final OfferRepository offers;
    private final RiderRepository riders;
    private final RestaurantRepository restaurants;
    private final LocationStore locations;
    private final SurgeMonitor surge;
    private final AppProperties.Dispatch settings;

    public DispatchService(DispatchQueue queue, OrderRepository orders, OfferRepository offers,
                           RiderRepository riders, RestaurantRepository restaurants,
                           LocationStore locations, SurgeMonitor surge, AppProperties properties) {
        this.queue = queue;
        this.orders = orders;
        this.offers = offers;
        this.riders = riders;
        this.restaurants = restaurants;
        this.locations = locations;
        this.surge = surge;
        this.settings = properties.dispatch();
    }

    /** Runs inside the transaction that changed the status, which already holds the order lock. */
    @EventListener
    public void onStatusChanged(OrderStatusChanged event) {
        switch (event.status()) {
            case READY -> queue.schedule(event.orderId(), Duration.ZERO);
            case DELIVERED, CANCELLED -> closeLiveOffer(event.orderId());
            default -> {
                // Nothing to do for the other statuses.
            }
        }
    }

    /** Handles one job from the queue: moves the order one step closer to having a rider. */
    @Transactional
    public void process(Long orderId) {
        Order order = orders.findByIdForUpdate(orderId).orElseThrow();
        if (order.getStatus() != OrderStatus.READY || order.getRiderId() != null) {
            queue.remove(orderId);
            return;
        }

        Optional<Offer> liveOffer = offers.findLiveOffer(orderId);
        if (liveOffer.isEmpty()) {
            offerToBestRider(order);
        } else if (liveOffer.get().isPastDeadline()) {
            expire(liveOffer.get());
        } else {
            queue.schedule(orderId, Duration.between(Instant.now(), liveOffer.get().getExpiresAt()));
        }
    }

    /**
     * Only frees the rider; the next rider is found by a new job that runs straight away. Changing
     * two riders in one transaction could deadlock with a worker changing the same two in reverse.
     */
    private void expire(Offer offer) {
        offer.setStatus(OfferStatus.EXPIRED);
        riders.releaseSlot(offer.getRiderId());
        queue.schedule(offer.getOrderId(), Duration.ZERO);
    }

    private void offerToBestRider(Order order) {
        for (Long riderId : findCandidates(order)) {
            // The slot is taken when the offer is made, so a rider never holds more offers than they can carry.
            if (riders.takeSlot(riderId) == 1) {
                offers.save(new Offer(order.getId(), riderId, Instant.now().plus(settings.offerTimeout())));
                queue.schedule(order.getId(), settings.offerTimeout());
                return;
            }
        }
        queue.schedule(order.getId(), settings.retryDelay());
    }

    /**
     * Free riders near the restaurant, best first: those asked least often about this order, then those
     * who can batch it with an order they are already collecting, then the nearest.
     */
    private List<Long> findCandidates(Order order) {
        Restaurant restaurant = restaurants.findById(order.getRestaurantId()).orElseThrow();
        double reach = surge.levelAt(restaurant.getId()).reach();
        List<Long> nearest = locations.findOnlineNear(restaurant.getLocation(), settings.radiusKm() * reach);
        if (nearest.isEmpty()) {
            return List.of();
        }
        Set<Long> free = new HashSet<>(riders.findIdsWithFreeSlot(nearest));
        List<Long> alreadyAsked = offers.findRidersAlreadyAsked(order.getId());

        Set<Long> canBatch = findRidersWhoCanBatch(order, settings.batchDropoffKm() * reach);

        // Sorting keeps the nearest-first order between riders who are otherwise equal.
        return nearest.stream()
                .filter(free::contains)
                .sorted(Comparator.comparing((Long riderId) -> Collections.frequency(alreadyAsked, riderId))
                        .thenComparing(riderId -> !canBatch.contains(riderId))) // false sorts first
                .toList();
    }

    /** Riders on their way to the same restaurant, for a customer who lives close to this one. */
    private Set<Long> findRidersWhoCanBatch(Order order, double maxKmApart) {
        return orders.findAwaitingPickup(order.getRestaurantId()).stream()
                .filter(other -> other.getDropoff().distanceKmTo(order.getDropoff()) <= maxKmApart)
                .map(Order::getRiderId)
                .collect(Collectors.toSet());
    }

    /** The order is finished, so its rider gets the slot back. */
    private void closeLiveOffer(Long orderId) {
        offers.findLiveOffer(orderId).ifPresent(offer -> {
            if (offer.isPending()) {
                offer.setStatus(OfferStatus.WITHDRAWN);
            }
            riders.releaseSlot(offer.getRiderId());
        });
    }
}
