package com.banking.staff;

import com.banking.account.repository.AccountRepository;
import com.banking.common.enums.AccountStatus;
import com.banking.common.enums.CustomerStatus;
import com.banking.common.enums.TransactionStatus;
import com.banking.common.enums.TransactionType;
import com.banking.common.exception.BadRequestException;
import com.banking.common.exception.ResourceNotFoundException;
import com.banking.customer.repository.CustomerRepository;
import com.banking.ledger.service.LedgerService;
import com.banking.staff.dto.DashboardResponse;
import com.banking.staff.dto.StaffTransactionDetailResponse;
import com.banking.staff.service.StaffServiceImpl;
import com.banking.testsupport.TestData;
import com.banking.transaction.entity.BankTransaction;
import com.banking.transaction.repository.BankTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffServiceImplTest {

    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private AccountRepository accountRepository;
    @Mock
    private BankTransactionRepository transactionRepository;
    @Mock
    private LedgerService ledgerService;

    private StaffServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new StaffServiceImpl(customerRepository, accountRepository, transactionRepository, ledgerService);
    }

    @Test
    void dashboardAggregatesCountsAndBalances() {
        when(customerRepository.count()).thenReturn(10L);
        when(customerRepository.countByStatus(CustomerStatus.ACTIVE)).thenReturn(7L);
        when(customerRepository.countByStatus(CustomerStatus.INACTIVE)).thenReturn(2L);
        when(customerRepository.countByStatus(CustomerStatus.SUSPENDED)).thenReturn(1L);
        when(accountRepository.count()).thenReturn(12L);
        when(accountRepository.countByStatus(AccountStatus.ACTIVE)).thenReturn(11L);
        when(accountRepository.countByStatus(AccountStatus.INACTIVE)).thenReturn(1L);
        when(accountRepository.sumAllBalances()).thenReturn(new BigDecimal("125000.50"));
        when(transactionRepository.countByTypeAndStatusAndCreatedAtGreaterThanEqual(
                eq(TransactionType.DEPOSIT), eq(TransactionStatus.COMPLETED), any(LocalDateTime.class))).thenReturn(4L);
        when(transactionRepository.countByTypeAndStatusAndCreatedAtGreaterThanEqual(
                eq(TransactionType.WITHDRAWAL), eq(TransactionStatus.COMPLETED), any(LocalDateTime.class))).thenReturn(2L);
        when(transactionRepository.countByTypeAndStatusAndCreatedAtGreaterThanEqual(
                eq(TransactionType.TRANSFER), eq(TransactionStatus.COMPLETED), any(LocalDateTime.class))).thenReturn(3L);
        when(transactionRepository.sumAmountSince(eq(TransactionStatus.COMPLETED), any(LocalDateTime.class)))
                .thenReturn(new BigDecimal("9000.00"));

        DashboardResponse d = service.dashboard();

        assertThat(d.totalCustomers()).isEqualTo(10);
        assertThat(d.suspendedCustomers()).isEqualTo(1);
        assertThat(d.activeAccounts()).isEqualTo(11);
        assertThat(d.totalBalance()).isEqualByComparingTo("125000.50");
        assertThat(d.transactionsToday()).isEqualTo(9);
        assertThat(d.volumeToday()).isEqualByComparingTo("9000.00");
    }

    @Test
    void dashboardTreatsEmptyBankAsZeroNotNull() {
        DashboardResponse d = service.dashboard(); // unstubbed mocks return 0 / null

        assertThat(d.totalBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(d.volumeToday()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void invalidDateRangeIsRejected() {
        assertThatThrownBy(() -> service.searchTransactions(null, null, null,
                LocalDate.of(2026, 12, 31), LocalDate.of(2026, 1, 1), null, null, 0, 20))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void invalidAmountRangeIsRejected() {
        assertThatThrownBy(() -> service.searchTransactions(null, null, null, null, null,
                new BigDecimal("500"), new BigDecimal("100"), 0, 20))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void unknownReferenceIsNotFound() {
        when(transactionRepository.findByReference("NOPE")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getTransactionByReference("NOPE"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void referenceLookupReturnsTransactionWithLedgerEntries() {
        BankTransaction tx = new BankTransaction();
        ReflectionTestUtils.setField(tx, "id", 5L);
        tx.setReference("TXN-5");
        tx.setType(TransactionType.DEPOSIT);
        tx.setStatus(TransactionStatus.COMPLETED);
        tx.setAmount(new BigDecimal("10.00"));
        tx.setDestinationAccount(TestData.account(1L, 10L, "100000000001", "10.00", AccountStatus.ACTIVE));
        when(transactionRepository.findByReference("TXN-5")).thenReturn(Optional.of(tx));
        when(ledgerService.getEntries(5L)).thenReturn(List.of());

        StaffTransactionDetailResponse detail = service.getTransactionByReference(" TXN-5 ");

        assertThat(detail.transaction().reference()).isEqualTo("TXN-5");
        assertThat(detail.ledgerEntries()).isEmpty();
    }
}
