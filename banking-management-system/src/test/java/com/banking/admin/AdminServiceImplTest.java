package com.banking.admin;

import com.banking.admin.dto.CreateStaffUserRequest;
import com.banking.admin.service.AdminServiceImpl;
import com.banking.common.enums.RoleName;
import com.banking.common.exception.BadRequestException;
import com.banking.common.exception.DuplicateResourceException;
import com.banking.customer.entity.User;
import com.banking.customer.repository.UserRepository;
import com.banking.role.dto.UserResponse;
import com.banking.role.entity.Role;
import com.banking.role.service.RoleService;
import com.banking.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleService roleService;
    @Mock
    private PasswordEncoder passwordEncoder;

    private AdminServiceImpl service;
    private final CustomUserDetails admin =
            new CustomUserDetails(1L, "admin@test.com", "h", RoleName.ADMIN, null, true);

    @BeforeEach
    void setUp() {
        service = new AdminServiceImpl(userRepository, roleService, passwordEncoder);
    }

    private Role role(RoleName name) {
        Role r = new Role();
        r.setName(name);
        return r;
    }

    @Test
    void createsStaffUserWithHashedPassword() {
        when(userRepository.existsByEmail("boss@test.com")).thenReturn(false);
        when(roleService.getRole(RoleName.BANK_MANAGER)).thenReturn(role(RoleName.BANK_MANAGER));
        when(passwordEncoder.encode("Password@123")).thenReturn("HASH");

        UserResponse response = service.createStaffUser(
                new CreateStaffUserRequest("Boss@Test.com", "Password@123", RoleName.BANK_MANAGER));

        assertThat(response.email()).isEqualTo("boss@test.com");
        assertThat(response.role()).isEqualTo(RoleName.BANK_MANAGER);
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("HASH");
    }

    @Test
    void customerRoleCannotBeCreatedThroughStaffEndpoint() {
        assertThatThrownBy(() -> service.createStaffUser(
                new CreateStaffUserRequest("x@test.com", "Password@123", RoleName.CUSTOMER)))
                .isInstanceOf(BadRequestException.class);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void duplicateEmailIsRejected() {
        when(userRepository.existsByEmail("boss@test.com")).thenReturn(true);

        assertThatThrownBy(() -> service.createStaffUser(
                new CreateStaffUserRequest("boss@test.com", "Password@123", RoleName.ADMIN)))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void adminCannotDisableSelf() {
        assertThatThrownBy(() -> service.setUserEnabled(admin, 1L, false)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void adminDisablesAnotherUser() {
        User target = new User();
        ReflectionTestUtils.setField(target, "id", 2L);
        target.setEmail("u2@test.com");
        target.setRole(role(RoleName.CUSTOMER));
        target.setEnabled(true);
        when(userRepository.findByIdWithRoleAndCustomer(2L)).thenReturn(Optional.of(target));

        UserResponse response = service.setUserEnabled(admin, 2L, false);

        assertThat(response.enabled()).isFalse();
    }
}
