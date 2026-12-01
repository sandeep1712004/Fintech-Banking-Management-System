package com.banking.customer.dto.request;

import com.banking.common.validation.MobileNumber;
import com.banking.common.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record RegisterCustomerRequest(
        @NotBlank @Size(max = 60) String firstName,
        @NotBlank @Size(max = 60) String lastName,
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank @MobileNumber String mobile,
        @NotNull @Past LocalDate dateOfBirth,
        @Size(max = 255) String address,
        @NotBlank @StrongPassword String password) {
}
