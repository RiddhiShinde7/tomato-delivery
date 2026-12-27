package com.tomato.order;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByCustomerIdAndIdempotencyKey(Long customerId, String idempotencyKey);

    Optional<Order> findFirstByCustomerIdOrderByIdDesc(Long customerId);

    List<Order> findTop50ByCustomerIdOrderByIdDesc(Long customerId);

    List<Order> findTop50ByRestaurantIdOrderByIdDesc(Long restaurantId);

    List<Order> findTop50ByRiderIdOrderByIdDesc(Long riderId);

    List<Order> findTop50ByOrderByIdDesc();

    @Query("select o.status as status, count(o) as total from Order o where o.createdAt >= :since group by o.status")
    List<StatusCount> countByStatusSince(Instant since);

    interface StatusCount {

        OrderStatus getStatus();

        Long getTotal();
    }

    List<Order> findTop500ByStatusInOrderById(Collection<OrderStatus> statuses);

    /** Orders whose rider is still on the way to this restaurant. */
    @Query("select o from Order o where o.restaurantId = :restaurantId and o.status = READY and o.riderId is not null")
    List<Order> findAwaitingPickup(Long restaurantId);

    /** Locks the row, so two status changes on the same order happen one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(Long id);
}
