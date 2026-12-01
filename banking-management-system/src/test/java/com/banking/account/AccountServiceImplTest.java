package com.banking.account;

import com.banking.account.dto.AccountResponse;
import com.banking.account.dto.CreateAccountRequest;
import com.banking.account.entity.Account;
import com.banking.account.repository.AccountRepository;
import com.banking.account.service.AccountServiceImpl;
import com.banking.account.validator.AccountAccessValidator;
import com.banking.common.enums.AccountStatus;
import com.banking.common.enums.AccountType;
import com.banking.common.enums.CustomerStatus;
import com.banking.common.exception.ResourceNotFoundException;
import com.banking.common.exception.UnauthorizedAccessException;
import com.banking.common.util.AccountNumberGenerator;
import com.banking.customer.entity.Customer;
import com.banking.customer.repository.CustomerRepository;
import com.banking.testsupport.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceImplTest {

    @Mock
    private AccountRepository accountRepository;
    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private AccountNumberGenerator accountNumberGenerator;

    private AccountServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AccountServiceImpl(accountRepository, customerRepository, accountNumberGenerator,
                new AccountAccessValidator());
    }

    private Customer customer(long id, CustomerStatus status) {
        Customer c = new Customer();
        ReflectionTestUtils.setField(c, "id", id);
        c.setStatus(status);
        return c;
    }

    @Test
    void customerOpensAccountForThemselvesWithZeroBalance() {
        when(customerRepository.findById(10L)).thenReturn(Optional.of(customer(10L, CustomerStatus.ACTIVE)));
        when(accountNumberGenerator.next()).thenReturn("100000000001");
        when(accountRepository.existsByAccountNumber("100000000001")).thenReturn(false);

        AccountResponse response = service.createAccount(TestData.customerCaller(1L, 10L),
                new CreateAccountRequest(null, AccountType.SAVINGS));

        assertThat(response.accountNumber()).isEqualTo("100000000001");
        assertThat(response.customerId()).isEqualTo(10L);
        assertThat(response.balance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(response.status()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void customerCannotOpenAccountForSomeoneElse() {
        assertThatThrownBy(() -> service.createAccount(TestData.customerCaller(1L, 10L),
                new CreateAccountRequest(11L, AccountType.SAVINGS)))
                .isInstanceOf(UnauthorizedAccessException.class);
        verify(accountRepository, never()).save(any(Account.class));
    }

    @Test
    void unknownAccountIsReportedAsNotFound() {
        when(accountRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getAccount(TestData.staffCaller(), 404L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void customerCannotReadAnotherCustomersAccount() {
        Account other = TestData.account(5L, 99L, "100000000005", "100.00", AccountStatus.ACTIVE);
        when(accountRepository.findById(5L)).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> service.getBalance(TestData.customerCaller(1L, 10L), 5L))
                .isInstanceOf(UnauthorizedAccessException.class);
    }

    @Test
    void staffCanReadAnyAccount() {
        Account other = TestData.account(5L, 99L, "100000000005", "100.00", AccountStatus.ACTIVE);
        when(accountRepository.findById(5L)).thenReturn(Optional.of(other));

        assertThat(service.getBalance(TestData.staffCaller(), 5L).balance()).isEqualByComparingTo("100.00");
    }

    @Test
    void deactivateLocksRowAndFlipsStatus() {
        Account account = TestData.account(5L, 99L, "100000000005", "100.00", AccountStatus.ACTIVE);
        when(accountRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(account));

        assertThat(service.deactivate(5L).status()).isEqualTo(AccountStatus.INACTIVE);
    }
}
