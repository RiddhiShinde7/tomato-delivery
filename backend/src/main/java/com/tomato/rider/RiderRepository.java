package com.tomato.rider;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface RiderRepository extends JpaRepository<Rider, Long> {

    @Query("select r.id from Rider r where r.id in :ids and r.activeOrders < r.capacity")
    List<Long> findIdsWithFreeSlot(Collection<Long> ids);

    /**
     * Takes one slot if the rider has one free. The check and the change are a single statement, so
     * two workers can never both take the last slot.
     *
     * @return 1 if a slot was taken, 0 if the rider was full
     */
    @Modifying
    @Query("update Rider r set r.activeOrders = r.activeOrders + 1 where r.id = :id and r.activeOrders < r.capacity")
    int takeSlot(Long id);

    @Modifying
    @Query("update Rider r set r.activeOrders = r.activeOrders - 1 where r.id = :id and r.activeOrders > 0")
    int releaseSlot(Long id);
}
