package com.tomato.demo;

import com.tomato.auth.Role;
import com.tomato.auth.User;
import com.tomato.auth.UserRepository;
import com.tomato.common.GeoPoint;
import com.tomato.restaurant.Restaurant;
import com.tomato.restaurant.RestaurantRepository;
import com.tomato.rider.Rider;
import com.tomato.rider.RiderRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Creates accounts that visitors can sign in to with one click. Only runs when DEMO_ENABLED=true. */
@Component
@ConditionalOnProperty("app.demo.enabled")
public class DemoData implements ApplicationRunner {

    static final String PASSWORD = "tomato-demo";

    /** @param location only for restaurants */
    record Account(Role role, String name, String email, GeoPoint location) {
    }

    static final List<Account> ACCOUNTS = List.of(
            new Account(Role.CUSTOMER, "Asha", "asha@demo.tomato", null),
            new Account(Role.RESTAURANT, "Spice Route Kitchen", "spice@demo.tomato", new GeoPoint(12.9738, 77.6119)),
            new Account(Role.RESTAURANT, "Dosa Corner", "dosa@demo.tomato", new GeoPoint(12.9634, 77.5855)),
            new Account(Role.RESTAURANT, "Napoli Slice", "napoli@demo.tomato", new GeoPoint(12.9784, 77.6408)),
            new Account(Role.RIDER, "Ravi", "ravi@demo.tomato", null),
            new Account(Role.RIDER, "Meera", "meera@demo.tomato", null),
            new Account(Role.ADMIN, "Priya", "ops@demo.tomato", null));

    private final UserRepository users;
    private final RestaurantRepository restaurants;
    private final RiderRepository riders;
    private final PasswordEncoder passwordEncoder;

    public DemoData(UserRepository users, RestaurantRepository restaurants, RiderRepository riders,
                    PasswordEncoder passwordEncoder) {
        this.users = users;
        this.restaurants = restaurants;
        this.riders = riders;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (Account account : ACCOUNTS) {
            if (!users.existsByEmail(account.email())) {
                create(account);
            }
        }
    }

    private void create(Account account) {
        User user = users.save(new User(account.name(), account.email(), passwordEncoder.encode(PASSWORD),
                account.role()));
        if (account.role() == Role.RESTAURANT) {
            restaurants.save(new Restaurant(user.getId(), account.name(), account.location()));
        }
        if (account.role() == Role.RIDER) {
            riders.save(new Rider(user.getId(), Rider.DEFAULT_CAPACITY));
        }
    }
}
