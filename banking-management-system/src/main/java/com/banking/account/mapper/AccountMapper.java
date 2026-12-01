package com.banking.account.mapper;

import com.banking.account.dto.AccountResponse;
import com.banking.account.dto.BalanceResponse;
import com.banking.account.entity.Account;
import com.banking.common.constants.AppConstants;

import java.time.LocalDateTime;

public final class AccountMapper {

    private AccountMapper() {
    }

    public static AccountResponse toResponse(Account a) {
        return new AccountResponse(a.getId(), a.getAccountNumber(), a.getCustomerId(), a.getAccountType(),
                a.getStatus(), a.getBalance(), a.getCreatedAt());
    }

    public static BalanceResponse toBalance(Account a) {
        return new BalanceResponse(a.getId(), a.getAccountNumber(), a.getBalance(), AppConstants.CURRENCY,
                LocalDateTime.now());
    }
}
