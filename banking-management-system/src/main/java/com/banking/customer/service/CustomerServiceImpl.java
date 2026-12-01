package com.banking.customer.service;

import com.banking.common.constants.AppConstants;
import com.banking.common.enums.CustomerStatus;
import com.banking.common.enums.RoleName;
import com.banking.common.exception.BadRequestException;
import com.banking.common.exception.DuplicateResourceException;
import com.banking.common.exception.ResourceNotFoundException;
import com.banking.common.exception.UnauthorizedAccessException;
import com.banking.customer.dto.request.RegisterCustomerRequest;
import com.banking.customer.dto.request.UpdateCustomerRequest;
import com.banking.customer.dto.response.CustomerResponse;
import com.banking.customer.entity.Customer;
import com.banking.customer.entity.User;
import com.banking.customer.mapper.CustomerMapper;
import com.banking.customer.repository.CustomerRepository;
import com.banking.customer.repository.UserRepository;
import com.banking.role.service.RoleService;
import com.banking.security.CustomUserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Locale;

@Service
public class CustomerServiceImpl implements CustomerService {

    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final RoleService roleService;
    private final PasswordEncoder passwordEncoder;

    public CustomerServiceImpl(CustomerRepository customerRepository, UserRepository userRepository,
                               RoleService roleService, PasswordEncoder passwordEncoder) {
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
        this.roleService = roleService;
        this.passwordEncoder = passwordEncoder;
    }

    /** Creates the Customer and its login User atomically: both are saved or neither is. */
    @Override
    @Transactional
    public CustomerResponse register(RegisterCustomerRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        if (customerRepository.existsByEmail(email) || userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email is already registered");
        }
        if (customerRepository.existsByMobile(request.mobile())) {
            throw new DuplicateResourceException("Mobile number is already registered");
        }
        if (request.dateOfBirth().isAfter(LocalDate.now().minusYears(AppConstants.MIN_AGE_YEARS))) {
            throw new BadRequestException("Customer must be at least " + AppConstants.MIN_AGE_YEARS + " years old");
        }

        Customer customer = new Customer();
        customer.setFirstName(request.firstName().trim());
        customer.setLastName(request.lastName().trim());
        customer.setEmail(email);
        customer.setMobile(request.mobile());
        customer.setDateOfBirth(request.dateOfBirth());
        customer.setAddress(request.address());
        customer.setStatus(CustomerStatus.ACTIVE);
        customerRepository.save(customer);

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setEnabled(true);
        user.setRole(roleService.getRole(RoleName.CUSTOMER));
        user.setCustomer(customer);
        userRepository.save(user);

        return CustomerMapper.toResponse(customer);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerResponse getCustomer(CustomUserDetails caller, Long id) {
        assertCanAccess(caller, id);
        return CustomerMapper.toResponse(findCustomer(id));
    }

    @Override
    @Transactional
    public CustomerResponse updateCustomer(CustomUserDetails caller, Long id, UpdateCustomerRequest request) {
        assertCanAccess(caller, id);
        Customer customer = findCustomer(id);

        if (!request.mobile().equals(customer.getMobile())
                && customerRepository.existsByMobileAndIdNot(request.mobile(), id)) {
            throw new DuplicateResourceException("Mobile number is already registered");
        }
        customer.setFirstName(request.firstName().trim());
        customer.setLastName(request.lastName().trim());
        customer.setMobile(request.mobile());
        customer.setAddress(request.address());
        return CustomerMapper.toResponse(customer); // dirty checking flushes the UPDATE on commit
    }

    @Override
    @Transactional
    public CustomerResponse updateStatus(Long id, CustomerStatus status) {
        Customer customer = findCustomer(id);
        customer.setStatus(status);
        return CustomerMapper.toResponse(customer);
    }

    private Customer findCustomer(Long id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", id));
    }

    private void assertCanAccess(CustomUserDetails caller, Long customerId) {
        if (caller.isStaff()) {
            return;
        }
        if (caller.getCustomerId() == null || !caller.getCustomerId().equals(customerId)) {
            throw new UnauthorizedAccessException("You can only access your own customer profile");
        }
    }
}
