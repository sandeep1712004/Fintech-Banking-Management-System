package com.banking.role.service;

import com.banking.common.enums.RoleName;
import com.banking.common.response.PageResponse;
import com.banking.role.dto.UserResponse;
import com.banking.security.CustomUserDetails;

public interface UserRoleService {

    PageResponse<UserResponse> listUsers(String emailFilter, int page, int size);

    UserResponse getUser(Long userId);

    UserResponse changeRole(CustomUserDetails caller, Long userId, RoleName newRole);
}
