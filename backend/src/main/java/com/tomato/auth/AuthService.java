package com.tomato.auth;

import com.tomato.auth.AuthDtos.AuthResponse;
import com.tomato.auth.AuthDtos.LoginRequest;
import com.tomato.auth.AuthDtos.RegisterRequest;
import com.tomato.common.ApiException;
import com.tomato.restaurant.Restaurant;
import com.tomato.restaurant.RestaurantRepository;
import com.tomato.rider.Rider;
import com.tomato.rider.RiderRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository users;
    private final RestaurantRepository restaurants;
    private final RiderRepository riders;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthService(UserRepository users, RestaurantRepository restaurants, RiderRepository riders,
                       PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.users = users;
        this.restaurants = restaurants;
        this.riders = riders;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request.role() == Role.ADMIN) {
            throw ApiException.forbidden("Admin accounts cannot be registered");
        }
        if (request.role() == Role.RESTAURANT && request.location() == null) {
            throw ApiException.badRequest("LOCATION_REQUIRED", "A restaurant needs a location");
        }

        User user = saveUser(request);
        if (user.getRole() == Role.RESTAURANT) {
            restaurants.save(new Restaurant(user.getId(), user.getName(), request.location()));
        }
        if (user.getRole() == Role.RIDER) {
            int capacity = request.riderCapacity() == null ? Rider.DEFAULT_CAPACITY : request.riderCapacity();
            riders.save(new Rider(user.getId(), capacity));
        }
        return toResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        return users.findByEmail(normalise(request.email()))
                .filter(user -> user.getPasswordHash() != null)
                .filter(user -> passwordEncoder.matches(request.password(), user.getPasswordHash()))
                .map(this::toResponse)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                        "Wrong email or password"));
    }

    private User saveUser(RegisterRequest request) {
        String passwordHash = passwordEncoder.encode(request.password());
        try {
            return users.saveAndFlush(
                    new User(request.name(), normalise(request.email()), passwordHash, request.role()));
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("EMAIL_TAKEN", "An account with this email already exists");
        }
    }

    private AuthResponse toResponse(User user) {
        return new AuthResponse(user.getId(), user.getName(), user.getRole(), tokenService.createToken(user));
    }

    private String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
