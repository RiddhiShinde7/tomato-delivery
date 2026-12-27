package com.tomato.eval;

import com.tomato.auth.Role;
import com.tomato.auth.TokenService;
import com.tomato.auth.User;
import com.tomato.auth.UserRepository;
import com.tomato.common.GeoPoint;
import com.tomato.eval.EvalDtos.Actor;
import com.tomato.eval.EvalDtos.CreateActorsRequest;
import com.tomato.eval.EvalDtos.CreateActorsResponse;
import com.tomato.eval.EvalDtos.RiderActor;
import com.tomato.location.LocationStore;
import com.tomato.restaurant.Restaurant;
import com.tomato.restaurant.RestaurantRepository;
import com.tomato.rider.Rider;
import com.tomato.rider.RiderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.stream.Stream;

@Service
public class EvalService {

    /** About 1 km. */
    private static final double MAX_OFFSET_DEGREES = 0.01;

    private final UserRepository users;
    private final RestaurantRepository restaurants;
    private final RiderRepository riders;
    private final TokenService tokenService;
    private final LocationStore locations;

    public EvalService(UserRepository users, RestaurantRepository restaurants, RiderRepository riders,
                       TokenService tokenService, LocationStore locations) {
        this.users = users;
        this.restaurants = restaurants;
        this.riders = riders;
        this.tokenService = tokenService;
        this.locations = locations;
    }

    @Transactional
    public CreateActorsResponse createActors(CreateActorsRequest request) {
        return new CreateActorsResponse(
                repeat(request.riders(), () -> createRider(request)),
                repeat(request.restaurants(), () -> createRestaurant(request.near())),
                repeat(request.customers(), this::createCustomer));
    }

    /** Riders start online at a random point nearby. Like any rider, they go offline if they never ping. */
    private RiderActor createRider(CreateActorsRequest request) {
        User user = users.save(User.withoutLogin("Eval rider", Role.RIDER));
        riders.save(new Rider(user.getId(), request.riderCapacity()));
        locations.save(user.getId(), randomPointNear(request.near()));
        return new RiderActor(user.getId(), tokenService.createToken(user), request.riderCapacity());
    }

    private Actor createRestaurant(GeoPoint near) {
        User user = users.save(User.withoutLogin("Eval restaurant", Role.RESTAURANT));
        restaurants.save(new Restaurant(user.getId(), user.getName(), randomPointNear(near)));
        return new Actor(user.getId(), tokenService.createToken(user));
    }

    private Actor createCustomer() {
        User user = users.save(User.withoutLogin("Eval customer", Role.CUSTOMER));
        return new Actor(user.getId(), tokenService.createToken(user));
    }

    private GeoPoint randomPointNear(GeoPoint near) {
        return new GeoPoint(near.lat() + randomOffset(), near.lng() + randomOffset());
    }

    private double randomOffset() {
        return ThreadLocalRandom.current().nextDouble(-MAX_OFFSET_DEGREES, MAX_OFFSET_DEGREES);
    }

    private <T> List<T> repeat(int times, Supplier<T> create) {
        return Stream.generate(create).limit(times).toList();
    }
}
