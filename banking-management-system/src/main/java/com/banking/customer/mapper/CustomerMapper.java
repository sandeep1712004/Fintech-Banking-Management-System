package com.banking.customer.mapper;

import com.banking.customer.dto.response.CustomerResponse;
import com.banking.customer.entity.Customer;

public final class CustomerMapper {

    private CustomerMapper() {
    }

    public static CustomerResponse toResponse(Customer c) {
        return new CustomerResponse(c.getId(), c.getFirstName(), c.getLastName(), c.getEmail(), c.getMobile(),
                c.getDateOfBirth(), c.getAddress(), c.getStatus(), c.getCreatedAt(), c.getUpdatedAt());
    }
}
