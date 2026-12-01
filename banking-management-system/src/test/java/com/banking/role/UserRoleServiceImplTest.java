package com.banking.role;

import com.banking.common.enums.RoleName;
import com.banking.common.exception.BadRequestException;
import com.banking.common.exception.ResourceNotFoundException;
import com.banking.customer.entity.Customer;
import com.banking.customer.entity.User;
import com.banking.customer.repository.UserRepository;
import com.banking.role.dto.UserResponse;
import com.banking.role.entity.Role;
import com.banking.role.service.RoleService;
import com.banking.role.service.UserRoleServiceImpl;
import com.banking.security.CustomUserDetails;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserRoleServiceImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleService roleService;

    private UserRoleServiceImpl service;
    private final CustomUserDetails admin =
            new CustomUserDetails(1L, "admin@test.com", "h", RoleName.ADMIN, null, true);

    @BeforeEach
    void setUp() {
        service = new UserRoleServiceImpl(userRepository, roleService);
    }

    private Role role(RoleName name) {
        Role r = new Role();
        r.setName(name);
        return r;
    }

    private User user(long id, RoleName roleName, boolean withCustomer) {
        User u = new User();
        ReflectionTestUtils.setField(u, "id", id);
        u.setEmail("u" + id + "@test.com");
        u.setRole(role(roleName));
        if (withCustomer) {
            Customer c = new Customer();
            ReflectionTestUtils.setField(c, "id", 10L);
            u.setCustomer(c);
        }
        return u;
    }

    @Test
    void adminPromotesCustomerToBankManager() {
        when(userRepository.findByIdWithRoleAndCustomer(2L)).thenReturn(Optional.of(user(2L, RoleName.CUSTOMER, true)));
        when(roleService.getRole(RoleName.BANK_MANAGER)).thenReturn(role(RoleName.BANK_MANAGER));

        UserResponse response = service.changeRole(admin, 2L, RoleName.BANK_MANAGER);

        assertThat(response.role()).isEqualTo(RoleName.BANK_MANAGER);
    }

    @Test
    void adminCannotChangeOwnRole() {
        assertThatThrownBy(() -> service.changeRole(admin, 1L, RoleName.CUSTOMER))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void sameRoleIsRejected() {
        when(userRepository.findByIdWithRoleAndCustomer(2L)).thenReturn(Optional.of(user(2L, RoleName.ADMIN, false)));

        assertThatThrownBy(() -> service.changeRole(admin, 2L, RoleName.ADMIN))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void staffWithoutCustomerProfileCannotBecomeCustomer() {
        when(userRepository.findByIdWithRoleAndCustomer(2L)).thenReturn(Optional.of(user(2L, RoleName.ADMIN, false)));

        assertThatThrownBy(() -> service.changeRole(admin, 2L, RoleName.CUSTOMER))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void unknownUserIsNotFound() {
        when(userRepository.findByIdWithRoleAndCustomer(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.changeRole(admin, 99L, RoleName.ADMIN))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
