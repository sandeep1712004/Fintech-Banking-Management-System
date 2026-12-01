package com.banking.account.dto;

import com.banking.common.enums.AccountStatus;
import com.banking.common.enums.AccountType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AccountResponse(
        Long id,
        String accountNumber,
        Long customerId,
        AccountType accountType,
        AccountStatus status,
        BigDecimal balance,
        LocalDateTime createdAt) {
}
