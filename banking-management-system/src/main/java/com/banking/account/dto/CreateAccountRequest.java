package com.banking.account.dto;

import com.banking.common.enums.AccountType;
import jakarta.validation.constraints.NotNull;

/** customerId is required for staff creating an account on a customer's behalf; ignored/validated for customers. */
public record CreateAccountRequest(Long customerId, @NotNull AccountType accountType) {
}
