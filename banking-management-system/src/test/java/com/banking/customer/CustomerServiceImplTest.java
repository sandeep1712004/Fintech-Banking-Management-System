package com.banking.customer;

import com.banking.common.enums.RoleName;
import com.banking.common.exception.DuplicateResourceException;
import com.banking.common.exception.UnauthorizedAccessException;
import com.banking.customer.dto.request.RegisterCustomerRequest;
import com.banking.customer.dto.response.CustomerResponse;
import com.banking.customer.entity.Customer;
import com.banking.customer.entity.User;
import com.banking.customer.repository.CustomerRepository;
import com.banking.customer.repository.UserRepository;
import com.banking.customer.service.CustomerServiceImpl;
import com.banking.role.entity.Role;
import com.banking.role.service.RoleService;
import com.banking.testsupport.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerServiceImplTest {

    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleService roleService;
    @Mock
    private PasswordEncoder passwordEncoder;

    private CustomerServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CustomerServiceImpl(customerRepository, userRepository, roleService, passwordEncoder);
    }

    private RegisterCustomerRequest request(String email) {
        return new RegisterCustomerRequest("Asha", "Kumar", email, "9876543210",
                LocalDate.of(1995, 5, 20), "Chennai", "Password@123");
    }

    @Test
    void registersCustomerAndHashesPassword() {
        Role role = new Role();
        role.setName(RoleName.CUSTOMER);
        when(customerRepository.existsByEmail("asha@test.com")).thenReturn(false);
        when(userRepository.existsByEmail("asha@test.com")).thenReturn(false);
        when(customerRepository.existsByMobile("9876543210")).thenReturn(false);
        when(roleService.getRole(RoleName.CUSTOMER)).thenReturn(role);
        when(passwordEncoder.encode("Password@123")).thenReturn("HASHED");

        CustomerResponse response = service.register(request("Asha@Test.com"));

        assertThat(response.email()).isEqualTo("asha@test.com");
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getPasswordHash()).isEqualTo("HASHED");
    }

    @Test
    void rejectsDuplicateEmail() {
        when(customerRepository.existsByEmail("asha@test.com")).thenReturn(true);

        assertThatThrownBy(() -> service.register(request("asha@test.com")))
                .isInstanceOf(DuplicateResourceException.class);
        verify(customerRepository, never()).save(any(Customer.class));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void customerCannotReadAnotherCustomersProfile() {
        assertThatThrownBy(() -> service.getCustomer(TestData.customerCaller(1L, 10L), 11L))
                .isInstanceOf(UnauthorizedAccessException.class);
    }
}
