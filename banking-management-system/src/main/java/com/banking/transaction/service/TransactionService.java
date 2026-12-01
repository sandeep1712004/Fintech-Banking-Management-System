package com.banking.transaction.service;

import com.banking.common.enums.TransactionType;
import com.banking.common.response.PageResponse;
import com.banking.security.CustomUserDetails;
import com.banking.transaction.dto.DepositRequest;
import com.banking.transaction.dto.TransactionResponse;
import com.banking.transaction.dto.TransferRequest;
import com.banking.transaction.dto.WithdrawRequest;

import java.time.LocalDate;

public interface TransactionService {

    TransactionResponse deposit(CustomUserDetails caller, String idempotencyKey, DepositRequest request);

    TransactionResponse withdraw(CustomUserDetails caller, String idempotencyKey, WithdrawRequest request);

    TransactionResponse transfer(CustomUserDetails caller, String idempotencyKey, TransferRequest request);

    PageResponse<TransactionResponse> getHistory(CustomUserDetails caller, Long accountId, TransactionType type,
                                                 LocalDate fromDate, LocalDate toDate,
                                                 int page, int size, String sortBy, String direction);
}
