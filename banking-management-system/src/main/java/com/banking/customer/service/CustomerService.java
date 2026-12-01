package com.banking.customer.service;

import com.banking.common.enums.CustomerStatus;
import com.banking.customer.dto.request.RegisterCustomerRequest;
import com.banking.customer.dto.request.UpdateCustomerRequest;
import com.banking.customer.dto.response.CustomerResponse;
import com.banking.security.CustomUserDetails;

public interface CustomerService {

    CustomerResponse register(RegisterCustomerRequest request);

    CustomerResponse getCustomer(CustomUserDetails caller, Long id);

    CustomerResponse updateCustomer(CustomUserDetails caller, Long id, UpdateCustomerRequest request);

    CustomerResponse updateStatus(Long id, CustomerStatus status);
}
