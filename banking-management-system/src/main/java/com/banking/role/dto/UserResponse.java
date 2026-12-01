package com.banking.role.dto;

import com.banking.common.enums.RoleName;

import java.time.LocalDateTime;

public record UserResponse(Long id, String email, RoleName role, Long customerId, boolean enabled,
                           LocalDateTime createdAt) {
}
