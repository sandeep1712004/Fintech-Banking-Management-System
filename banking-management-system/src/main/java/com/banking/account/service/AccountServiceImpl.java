package com.banking.account.service;

import com.banking.account.dto.AccountResponse;
import com.banking.account.dto.BalanceResponse;
import com.banking.account.dto.CreateAccountRequest;
import com.banking.account.entity.Account;
import com.banking.account.mapper.AccountMapper;
import com.banking.account.repository.AccountRepository;
import com.banking.account.validator.AccountAccessValidator;
import com.banking.common.enums.AccountStatus;
import com.banking.common.enums.CustomerStatus;
import com.banking.common.exception.BadRequestException;
import com.banking.common.exception.ResourceNotFoundException;
import com.banking.common.exception.UnauthorizedAccessException;
import com.banking.common.util.AccountNumberGenerator;
import com.banking.customer.entity.Customer;
import com.banking.customer.repository.CustomerRepository;
import com.banking.security.CustomUserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class AccountServiceImpl implements AccountService {

    private static final int MAX_NUMBER_ATTEMPTS = 5;

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;
    private final AccountNumberGenerator accountNumberGenerator;
    private final AccountAccessValidator accessValidator;

    public AccountServiceImpl(AccountRepository accountRepository, CustomerRepository customerRepository,
                              AccountNumberGenerator accountNumberGenerator, AccountAccessValidator accessValidator) {
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
        this.accountNumberGenerator = accountNumberGenerator;
        this.accessValidator = accessValidator;
    }

    @Override
    @Transactional
    public AccountResponse createAccount(CustomUserDetails caller, CreateAccountRequest request) {
        Long customerId = resolveCustomerId(caller, request);
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", customerId));
        if (customer.getStatus() != CustomerStatus.ACTIVE) {
            throw new BadRequestException("Accounts can only be opened for ACTIVE customers");
        }

        Account account = new Account();
        account.setAccountNumber(generateUniqueAccountNumber());
        account.setCustomer(customer);
        account.setAccountType(request.accountType());
        account.setStatus(AccountStatus.ACTIVE);
        accountRepository.save(account);
        return AccountMapper.toResponse(account);
    }

    @Override
    @Transactional(readOnly = true)
    public AccountResponse getAccount(CustomUserDetails caller, Long accountId) {
        return AccountMapper.toResponse(loadAuthorized(caller, accountId));
    }

    @Override
    @Transactional(readOnly = true)
    public BalanceResponse getBalance(CustomUserDetails caller, Long accountId) {
        return AccountMapper.toBalance(loadAuthorized(caller, accountId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccountResponse> listAccounts(CustomUserDetails caller, Long customerIdFilter) {
        Long customerId;
        if (caller.isStaff()) {
            if (customerIdFilter == null) {
                throw new BadRequestException("customerId query parameter is required for staff users");
            }
            customerId = customerIdFilter;
        } else {
            if (caller.getCustomerId() == null) {
                throw new UnauthorizedAccessException("No customer profile is linked to this user");
            }
            customerId = caller.getCustomerId();
        }
        return accountRepository.findByCustomerIdOrderByIdAsc(customerId).stream()
                .map(AccountMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public AccountResponse activate(Long accountId) {
        return changeStatus(accountId, AccountStatus.ACTIVE);
    }

    @Override
    @Transactional
    public AccountResponse deactivate(Long accountId) {
        return changeStatus(accountId, AccountStatus.INACTIVE);
    }

    /** Takes the row lock so a status change cannot interleave with an in-flight transaction on the account. */
    private AccountResponse changeStatus(Long accountId, AccountStatus status) {
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account", accountId));
        account.setStatus(status);
        return AccountMapper.toResponse(account);
    }

    private Account loadAuthorized(CustomUserDetails caller, Long accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account", accountId));
        accessValidator.assertCanAccess(caller, account);
        return account;
    }

    private Long resolveCustomerId(CustomUserDetails caller, CreateAccountRequest request) {
        if (caller.isStaff()) {
            if (request.customerId() == null) {
                throw new BadRequestException("customerId is required when creating an account for a customer");
            }
            return request.customerId();
        }
        if (caller.getCustomerId() == null) {
            throw new UnauthorizedAccessException("No customer profile is linked to this user");
        }
        if (request.customerId() != null && !request.customerId().equals(caller.getCustomerId())) {
            throw new UnauthorizedAccessException("You can only open accounts for yourself");
        }
        return caller.getCustomerId();
    }

    private String generateUniqueAccountNumber() {
        for (int i = 0; i < MAX_NUMBER_ATTEMPTS; i++) {
            String candidate = accountNumberGenerator.next();
            if (!accountRepository.existsByAccountNumber(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not generate a unique account number");
    }
}
