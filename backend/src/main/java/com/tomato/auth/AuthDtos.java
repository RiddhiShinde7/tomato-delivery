package com.tomato.auth;

import com.tomato.common.GeoPoint;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Request and response bodies for the auth endpoints. */
public final class AuthDtos {

    private AuthDtos() {
    }

    /**
     * @param location      required for restaurants, ignored for everyone else
     * @param riderCapacity how many orders a rider can carry; ignored for everyone else
     */
    public record RegisterRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotNull Role role,
            @Valid GeoPoint location,
            @Min(1) @Max(10) Integer riderCapacity) {
    }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    public record AuthResponse(Long id, String name, Role role, String token) {
    }
}
