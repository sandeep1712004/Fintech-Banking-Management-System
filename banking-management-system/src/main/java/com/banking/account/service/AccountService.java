package com.banking.account.service;

import com.banking.account.dto.AccountResponse;
import com.banking.account.dto.BalanceResponse;
import com.banking.account.dto.CreateAccountRequest;
import com.banking.security.CustomUserDetails;

import java.util.List;

public interface AccountService {

    AccountResponse createAccount(CustomUserDetails caller, CreateAccountRequest request);

    AccountResponse getAccount(CustomUserDetails caller, Long accountId);

    BalanceResponse getBalance(CustomUserDetails caller, Long accountId);

    List<AccountResponse> listAccounts(CustomUserDetails caller, Long customerIdFilter);

    AccountResponse activate(Long accountId);

    AccountResponse deactivate(Long accountId);
}
