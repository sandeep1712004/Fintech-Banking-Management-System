package com.banking.staff.service;

import com.banking.account.dto.AccountResponse;
import com.banking.common.enums.AccountStatus;
import com.banking.common.enums.AccountType;
import com.banking.common.enums.CustomerStatus;
import com.banking.common.enums.TransactionStatus;
import com.banking.common.enums.TransactionType;
import com.banking.common.response.PageResponse;
import com.banking.customer.dto.response.CustomerResponse;
import com.banking.staff.dto.DashboardResponse;
import com.banking.staff.dto.StaffTransactionDetailResponse;
import com.banking.transaction.dto.TransactionResponse;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface StaffService {

    DashboardResponse dashboard();

    PageResponse<CustomerResponse> searchCustomers(String search, CustomerStatus status, int page, int size);

    PageResponse<AccountResponse> searchAccounts(AccountStatus status, AccountType type, Long customerId,
                                                 int page, int size);

    PageResponse<TransactionResponse> searchTransactions(TransactionType type, TransactionStatus status,
                                                         String accountNumber, LocalDate fromDate, LocalDate toDate,
                                                         BigDecimal minAmount, BigDecimal maxAmount,
                                                         int page, int size);

    StaffTransactionDetailResponse getTransactionByReference(String reference);
}
