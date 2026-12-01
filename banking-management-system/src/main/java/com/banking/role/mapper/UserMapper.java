package com.banking.role.mapper;

import com.banking.customer.entity.User;
import com.banking.role.dto.UserResponse;

public final class UserMapper {

    private UserMapper() {
    }

    /** Expects role (and customer, when present) to be loaded. */
    public static UserResponse toResponse(User u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getRole().getName(),
                u.getCustomer() == null ? null : u.getCustomer().getId(), u.isEnabled(), u.getCreatedAt());
    }
}
