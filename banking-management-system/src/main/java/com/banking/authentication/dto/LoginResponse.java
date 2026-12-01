package com.banking.authentication.dto;

public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresInMs,
        Long userId,
        String email,
        String role,
        Long customerId) {
}
