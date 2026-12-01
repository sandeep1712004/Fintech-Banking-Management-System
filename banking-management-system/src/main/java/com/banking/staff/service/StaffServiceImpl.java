package com.banking.staff.service;

import com.banking.account.dto.AccountResponse;
import com.banking.account.mapper.AccountMapper;
import com.banking.account.repository.AccountRepository;
import com.banking.common.constants.AppConstants;
import com.banking.common.enums.AccountStatus;
import com.banking.common.enums.AccountType;
import com.banking.common.enums.CustomerStatus;
import com.banking.common.enums.TransactionStatus;
import com.banking.common.enums.TransactionType;
import com.banking.common.exception.BadRequestException;
import com.banking.common.exception.ResourceNotFoundException;
import com.banking.common.response.PageResponse;
import com.banking.customer.dto.response.CustomerResponse;
import com.banking.customer.mapper.CustomerMapper;
import com.banking.customer.repository.CustomerRepository;
import com.banking.ledger.service.LedgerService;
import com.banking.staff.dto.DashboardResponse;
import com.banking.staff.dto.StaffTransactionDetailResponse;
import com.banking.staff.specification.StaffSpecifications;
import com.banking.transaction.dto.TransactionResponse;
import com.banking.transaction.entity.BankTransaction;
import com.banking.transaction.mapper.TransactionMapper;
import com.banking.transaction.repository.BankTransactionRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Read-only back-office operations shared by ADMIN and BANK_MANAGER. */
@Service
@Transactional(readOnly = true)
public class StaffServiceImpl implements StaffService {

    private final CustomerRepository customerRepository;
    private final AccountRepository accountRepository;
    private final BankTransactionRepository transactionRepository;
    private final LedgerService ledgerService;

    public StaffServiceImpl(CustomerRepository customerRepository, AccountRepository accountRepository,
                            BankTransactionRepository transactionRepository, LedgerService ledgerService) {
        this.customerRepository = customerRepository;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerService = ledgerService;
    }

    @Override
    public DashboardResponse dashboard() {
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        TransactionStatus done = TransactionStatus.COMPLETED;

        long deposits = transactionRepository
                .countByTypeAndStatusAndCreatedAtGreaterThanEqual(TransactionType.DEPOSIT, done, startOfDay);
        long withdrawals = transactionRepository
                .countByTypeAndStatusAndCreatedAtGreaterThanEqual(TransactionType.WITHDRAWAL, done, startOfDay);
        long transfers = transactionRepository
                .countByTypeAndStatusAndCreatedAtGreaterThanEqual(TransactionType.TRANSFER, done, startOfDay);

        return new DashboardResponse(
                customerRepository.count(),
                customerRepository.countByStatus(CustomerStatus.ACTIVE),
                customerRepository.countByStatus(CustomerStatus.INACTIVE),
                customerRepository.countByStatus(CustomerStatus.SUSPENDED),
                accountRepository.count(),
                accountRepository.countByStatus(AccountStatus.ACTIVE),
                accountRepository.countByStatus(AccountStatus.INACTIVE),
                orZero(accountRepository.sumAllBalances()),
                deposits + withdrawals + transfers,
                deposits, withdrawals, transfers,
                orZero(transactionRepository.sumAmountSince(done, startOfDay)),
                LocalDateTime.now());
    }

    @Override
    public PageResponse<CustomerResponse> searchCustomers(String search, CustomerStatus status, int page, int size) {
        Pageable pageable = pageable(page, size, Sort.by("id"));
        return PageResponse.of(customerRepository
                .findAll(StaffSpecifications.customers(search, status), pageable)
                .map(CustomerMapper::toResponse));
    }

    @Override
    public PageResponse<AccountResponse> searchAccounts(AccountStatus status, AccountType type, Long customerId,
                                                        int page, int size) {
        Pageable pageable = pageable(page, size, Sort.by("id"));
        return PageResponse.of(accountRepository
                .findAll(StaffSpecifications.accounts(status, type, customerId), pageable)
                .map(AccountMapper::toResponse));
    }

    @Override
    public PageResponse<TransactionResponse> searchTransactions(TransactionType type, TransactionStatus status,
                                                                String accountNumber, LocalDate fromDate,
                                                                LocalDate toDate, BigDecimal minAmount,
                                                                BigDecimal maxAmount, int page, int size) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new BadRequestException("fromDate must not be after toDate");
        }
        if (minAmount != null && maxAmount != null && minAmount.compareTo(maxAmount) > 0) {
            throw new BadRequestException("minAmount must not be greater than maxAmount");
        }
        LocalDateTime from = fromDate == null ? null : fromDate.atStartOfDay();
        LocalDateTime to = toDate == null ? null : toDate.plusDays(1).atStartOfDay();
        Pageable pageable = pageable(page, size, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));

        return PageResponse.of(transactionRepository
                .findAll(StaffSpecifications.transactions(type, status, accountNumber, from, to, minAmount, maxAmount), pageable)
                .map(TransactionMapper::toResponse));
    }

    @Override
    public StaffTransactionDetailResponse getTransactionByReference(String reference) {
        BankTransaction transaction = transactionRepository.findByReference(reference.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Transaction", reference));
        return new StaffTransactionDetailResponse(TransactionMapper.toResponse(transaction),
                ledgerService.getEntries(transaction.getId()));
    }

    private static Pageable pageable(int page, int size, Sort sort) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), AppConstants.MAX_PAGE_SIZE), sort);
    }

    private static BigDecimal orZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
