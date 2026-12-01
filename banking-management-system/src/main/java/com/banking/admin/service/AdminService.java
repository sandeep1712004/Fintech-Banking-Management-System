package com.banking.admin.service;

import com.banking.admin.dto.CreateStaffUserRequest;
import com.banking.role.dto.UserResponse;
import com.banking.security.CustomUserDetails;

public interface AdminService {

    UserResponse createStaffUser(CreateStaffUserRequest request);

    UserResponse setUserEnabled(CustomUserDetails caller, Long userId, boolean enabled);
}
