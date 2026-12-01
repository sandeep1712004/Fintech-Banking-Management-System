package com.banking.role.service;

import com.banking.common.constants.AppConstants;
import com.banking.common.enums.RoleName;
import com.banking.common.exception.BadRequestException;
import com.banking.common.exception.ResourceNotFoundException;
import com.banking.common.response.PageResponse;
import com.banking.customer.entity.User;
import com.banking.customer.repository.UserRepository;
import com.banking.role.dto.UserResponse;
import com.banking.role.mapper.UserMapper;
import com.banking.security.CustomUserDetails;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserRoleServiceImpl implements UserRoleService {

    private final UserRepository userRepository;
    private final RoleService roleService;

    public UserRoleServiceImpl(UserRepository userRepository, RoleService roleService) {
        this.userRepository = userRepository;
        this.roleService = roleService;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> listUsers(String emailFilter, int page, int size) {
        String filter = emailFilter == null ? "" : emailFilter.trim();
        PageRequest pageable = PageRequest.of(Math.max(page, 0),
                Math.min(Math.max(size, 1), AppConstants.MAX_PAGE_SIZE), Sort.by("id"));
        return PageResponse.of(userRepository.searchByEmail(filter, pageable).map(UserRoleServiceImpl::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUser(Long userId) {
        return toResponse(find(userId));
    }

    /**
     * Rules: an admin cannot change their own role (this also guarantees the last ADMIN can never be removed),
     * the role must actually change, and CUSTOMER can only be assigned to users that have a customer profile.
     * Authorization is re-read from the database on every request, so the change takes effect immediately.
     */
    @Override
    @Transactional
    public UserResponse changeRole(CustomUserDetails caller, Long userId, RoleName newRole) {
        if (caller.getUserId().equals(userId)) {
            throw new BadRequestException("You cannot change your own role");
        }
        User user = find(userId);
        if (user.getRole().getName() == newRole) {
            throw new BadRequestException("User already has role " + newRole);
        }
        if (newRole == RoleName.CUSTOMER && user.getCustomer() == null) {
            throw new BadRequestException("CUSTOMER role requires a customer profile; this user has none");
        }
        user.setRole(roleService.getRole(newRole));
        return toResponse(user);
    }

    private User find(Long userId) {
        return userRepository.findByIdWithRoleAndCustomer(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
    }

    private static UserResponse toResponse(User u) {
        return UserMapper.toResponse(u);
    }
}
