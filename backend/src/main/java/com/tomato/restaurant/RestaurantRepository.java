package com.tomato.restaurant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface RestaurantRepository extends JpaRepository<Restaurant, Long> {

    /** Restaurants someone can sign in to. This leaves out the ones made by the eval hook. */
    @Query("select r from Restaurant r join User u on u.id = r.id where u.email is not null order by r.name")
    List<Restaurant> findAllRegistered();
}
