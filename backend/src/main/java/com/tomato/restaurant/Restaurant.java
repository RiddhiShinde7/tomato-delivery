package com.tomato.restaurant;

import com.tomato.common.GeoPoint;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Its id is the id of the user who runs it. */
@Entity
@Table(name = "restaurants")
public class Restaurant {

    @Id
    private Long id;

    private String name;

    @Embedded
    private GeoPoint location;

    protected Restaurant() {
    }

    public Restaurant(Long userId, String name, GeoPoint location) {
        this.id = userId;
        this.name = name;
        this.location = location;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public GeoPoint getLocation() {
        return location;
    }
}
