package com.banking.admin.service;

import com.banking.admin.dto.CreateStaffUserRequest;
import com.banking.common.enums.RoleName;
import com.banking.common.exception.BadRequestException;
import com.banking.common.exception.DuplicateResourceException;
import com.banking.common.exception.ResourceNotFoundException;
import com.banking.customer.entity.User;
import com.banking.customer.repository.UserRepository;
import com.banking.role.dto.UserResponse;
import com.banking.role.mapper.UserMapper;
import com.banking.role.service.RoleService;
import com.banking.security.CustomUserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AdminServiceImpl implements AdminService {

    private final UserRepository userRepository;
    private final RoleService roleService;
    private final PasswordEncoder passwordEncoder;

    public AdminServiceImpl(UserRepository userRepository, RoleService roleService, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleService = roleService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public UserResponse createStaffUser(CreateStaffUserRequest request) {
        if (request.role() == RoleName.CUSTOMER) {
            throw new BadRequestException("Staff users must be ADMIN or BANK_MANAGER; customers register themselves");
        }
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email is already registered");
        }
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setEnabled(true);
        user.setRole(roleService.getRole(request.role()));
        userRepository.save(user);
        return UserMapper.toResponse(user);
    }

    /** A disabled user is rejected on their next request, even with a still-valid token. */
    @Override
    @Transactional
    public UserResponse setUserEnabled(CustomUserDetails caller, Long userId, boolean enabled) {
        if (caller.getUserId().equals(userId)) {
            throw new BadRequestException("You cannot enable or disable your own user");
        }
        User user = userRepository.findByIdWithRoleAndCustomer(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
        user.setEnabled(enabled);
        return UserMapper.toResponse(user);
    }
}
