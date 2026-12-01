package com.banking.customer.dto.request;

import com.banking.common.validation.MobileNumber;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateCustomerRequest(
        @NotBlank @Size(max = 60) String firstName,
        @NotBlank @Size(max = 60) String lastName,
        @NotBlank @MobileNumber String mobile,
        @Size(max = 255) String address) {
}
