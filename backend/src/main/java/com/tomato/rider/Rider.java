package com.tomato.rider;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Its id is the id of the user who logs in as this rider. */
@Entity
@Table(name = "riders")
public class Rider {

    public static final int DEFAULT_CAPACITY = 2;

    @Id
    private Long id;

    /** How many orders this rider can carry at once. */
    private int capacity;

    /**
     * Slots in use. Read-only here: it only changes through the atomic updates in
     * {@link RiderRepository}, so parallel changes are never lost.
     */
    @Column(insertable = false, updatable = false)
    private int activeOrders;

    protected Rider() {
    }

    public Rider(Long userId, int capacity) {
        this.id = userId;
        this.capacity = capacity;
    }

    public Long getId() {
        return id;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getActiveOrders() {
        return activeOrders;
    }
}
