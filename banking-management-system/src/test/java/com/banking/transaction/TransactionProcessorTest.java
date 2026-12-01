package com.banking.transaction;

import com.banking.account.entity.Account;
import com.banking.account.repository.AccountRepository;
import com.banking.account.validator.AccountAccessValidator;
import com.banking.common.enums.AccountStatus;
import com.banking.common.enums.EntryType;
import com.banking.common.enums.TransactionStatus;
import com.banking.common.enums.TransactionType;
import com.banking.common.exception.AccountInactiveException;
import com.banking.common.exception.IdempotencyConflictException;
import com.banking.common.exception.InsufficientBalanceException;
import com.banking.common.exception.InvalidTransactionException;
import com.banking.common.exception.UnauthorizedAccessException;
import com.banking.common.util.ReferenceGenerator;
import com.banking.ledger.service.LedgerService;
import com.banking.security.CustomUserDetails;
import com.banking.testsupport.TestData;
import com.banking.transaction.dto.DepositRequest;
import com.banking.transaction.dto.TransactionResponse;
import com.banking.transaction.dto.TransferRequest;
import com.banking.transaction.dto.WithdrawRequest;
import com.banking.transaction.entity.BankTransaction;
import com.banking.transaction.repository.BankTransactionRepository;
import com.banking.transaction.service.TransactionProcessor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionProcessorTest {

    private static final String KEY = "key-12345678";
    private static final String HASH = "hash-a";

    @Mock
    private AccountRepository accountRepository;
    @Mock
    private BankTransactionRepository transactionRepository;
    @Mock
    private LedgerService ledgerService;
    @Mock
    private ReferenceGenerator referenceGenerator;

    private TransactionProcessor processor;
    private final CustomUserDetails owner = TestData.customerCaller(1L, 10L);

    @BeforeEach
    void setUp() {
        processor = new TransactionProcessor(accountRepository, transactionRepository, ledgerService,
                new AccountAccessValidator(), referenceGenerator);
        lenient().when(transactionRepository.findByRequestedByUserIdAndIdempotencyKey(any(), any()))
                .thenReturn(Optional.empty());
        lenient().when(transactionRepository.saveAndFlush(any(BankTransaction.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        lenient().when(referenceGenerator.next()).thenReturn("TXN-REF-1");
    }

    private Account active(long id, long customerId, String number, String balance) {
        return TestData.account(id, customerId, number, balance, AccountStatus.ACTIVE);
    }

    // ---------- deposit ----------

    @Test
    void depositCreditsAccountAndWritesCreditEntry() {
        Account account = active(1L, 10L, "100000000001", "100.00");
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        TransactionResponse response = processor.deposit(owner, KEY, HASH,
                new DepositRequest(1L, new BigDecimal("50.00"), "top-up"));

        assertThat(account.getBalance()).isEqualByComparingTo("150.00");
        assertThat(response.status()).isEqualTo(TransactionStatus.COMPLETED);
        assertThat(response.type()).isEqualTo(TransactionType.DEPOSIT);
        verify(ledgerService).recordEntry(any(BankTransaction.class), eq(account), eq(EntryType.CREDIT),
                eq(new BigDecimal("50.00")));
    }

    @Test
    void depositRejectsNegativeAndZeroAmounts() {
        assertThatThrownBy(() -> processor.deposit(owner, KEY, HASH, new DepositRequest(1L, new BigDecimal("-5"), null)))
                .isInstanceOf(InvalidTransactionException.class);
        assertThatThrownBy(() -> processor.deposit(owner, KEY, HASH, new DepositRequest(1L, BigDecimal.ZERO, null)))
                .isInstanceOf(InvalidTransactionException.class);
        verifyNoInteractions(accountRepository, ledgerService);
    }

    @Test
    void depositToInactiveAccountIsRejected() {
        Account account = TestData.account(1L, 10L, "100000000001", "100.00", AccountStatus.INACTIVE);
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> processor.deposit(owner, KEY, HASH, new DepositRequest(1L, BigDecimal.TEN, null)))
                .isInstanceOf(AccountInactiveException.class);
        verifyNoInteractions(ledgerService);
        assertThat(account.getBalance()).isEqualByComparingTo("100.00");
    }

    @Test
    void depositIntoSomeoneElsesAccountIsForbidden() {
        Account account = active(1L, 99L, "100000000001", "100.00");
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> processor.deposit(owner, KEY, HASH, new DepositRequest(1L, BigDecimal.TEN, null)))
                .isInstanceOf(UnauthorizedAccessException.class);
        verifyNoInteractions(ledgerService);
    }

    // ---------- withdraw ----------

    @Test
    void withdrawDebitsAccountAndWritesDebitEntry() {
        Account account = active(1L, 10L, "100000000001", "100.00");
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        processor.withdraw(owner, KEY, HASH, new WithdrawRequest(1L, new BigDecimal("40.00"), null));

        assertThat(account.getBalance()).isEqualByComparingTo("60.00");
        verify(ledgerService).recordEntry(any(BankTransaction.class), eq(account), eq(EntryType.DEBIT),
                eq(new BigDecimal("40.00")));
    }

    @Test
    void withdrawBeyondBalanceIsRejectedAndNothingIsWritten() {
        Account account = active(1L, 10L, "100000000001", "100.00");
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> processor.withdraw(owner, KEY, HASH,
                new WithdrawRequest(1L, new BigDecimal("100.01"), null)))
                .isInstanceOf(InsufficientBalanceException.class);

        assertThat(account.getBalance()).isEqualByComparingTo("100.00");
        verify(transactionRepository, never()).saveAndFlush(any(BankTransaction.class));
        verifyNoInteractions(ledgerService);
    }

    @Test
    void withdrawingExactBalanceLeavesZeroNotNegative() {
        Account account = active(1L, 10L, "100000000001", "100.00");
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(account));

        processor.withdraw(owner, KEY, HASH, new WithdrawRequest(1L, new BigDecimal("100.00"), null));

        assertThat(account.getBalance()).isEqualByComparingTo("0.00");
    }

    // ---------- transfer ----------

    @Test
    void transferMovesMoneyAndWritesBalancedLedger() {
        Account sender = active(1L, 10L, "100000000001", "50000.00");
        Account receiver = active(2L, 20L, "100000000002", "20000.00");
        when(accountRepository.findIdByAccountNumber("100000000002")).thenReturn(Optional.of(2L));
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sender));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(receiver));

        TransactionResponse response = processor.transfer(owner, KEY, HASH,
                new TransferRequest(1L, "100000000002", new BigDecimal("10000.00"), "rent"));

        assertThat(sender.getBalance()).isEqualByComparingTo("40000.00");
        assertThat(receiver.getBalance()).isEqualByComparingTo("30000.00");
        assertThat(response.status()).isEqualTo(TransactionStatus.COMPLETED);

        var order = inOrder(ledgerService);
        order.verify(ledgerService).recordEntry(any(BankTransaction.class), eq(sender), eq(EntryType.DEBIT),
                eq(new BigDecimal("10000.00")));
        order.verify(ledgerService).recordEntry(any(BankTransaction.class), eq(receiver), eq(EntryType.CREDIT),
                eq(new BigDecimal("10000.00")));
        order.verify(ledgerService).assertBalanced(any(BankTransaction.class));
    }

    @Test
    void transferLocksAccountsInAscendingIdOrderRegardlessOfDirection() {
        Account low = active(1L, 20L, "100000000001", "500.00");
        Account high = active(2L, 10L, "100000000002", "500.00");
        when(accountRepository.findIdByAccountNumber("100000000001")).thenReturn(Optional.of(1L));
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(low));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(high));

        // sender is account 2 (higher id) paying account 1: lock order must still be 1 then 2
        processor.transfer(owner, KEY, HASH, new TransferRequest(2L, "100000000001", new BigDecimal("100.00"), null));

        var order = inOrder(accountRepository);
        order.verify(accountRepository).findByIdForUpdate(1L);
        order.verify(accountRepository).findByIdForUpdate(2L);
        assertThat(high.getBalance()).isEqualByComparingTo("400.00");
        assertThat(low.getBalance()).isEqualByComparingTo("600.00");
    }

    @Test
    void transferToSameAccountIsRejected() {
        when(accountRepository.findIdByAccountNumber("100000000001")).thenReturn(Optional.of(1L));

        assertThatThrownBy(() -> processor.transfer(owner, KEY, HASH,
                new TransferRequest(1L, "100000000001", BigDecimal.TEN, null)))
                .isInstanceOf(InvalidTransactionException.class);
        verify(accountRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void transferWithInsufficientFundsChangesNothing() {
        Account sender = active(1L, 10L, "100000000001", "100.00");
        Account receiver = active(2L, 20L, "100000000002", "20.00");
        when(accountRepository.findIdByAccountNumber("100000000002")).thenReturn(Optional.of(2L));
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sender));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(receiver));

        assertThatThrownBy(() -> processor.transfer(owner, KEY, HASH,
                new TransferRequest(1L, "100000000002", new BigDecimal("500.00"), null)))
                .isInstanceOf(InsufficientBalanceException.class);

        assertThat(sender.getBalance()).isEqualByComparingTo("100.00");
        assertThat(receiver.getBalance()).isEqualByComparingTo("20.00");
        verifyNoInteractions(ledgerService);
        verify(transactionRepository, never()).saveAndFlush(any(BankTransaction.class));
    }

    @Test
    void transferToInactiveReceiverIsRejectedBeforeAnyBalanceChange() {
        Account sender = active(1L, 10L, "100000000001", "100.00");
        Account receiver = TestData.account(2L, 20L, "100000000002", "20.00", AccountStatus.INACTIVE);
        when(accountRepository.findIdByAccountNumber("100000000002")).thenReturn(Optional.of(2L));
        when(accountRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sender));
        when(accountRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(receiver));

        assertThatThrownBy(() -> processor.transfer(owner, KEY, HASH,
                new TransferRequest(1L, "100000000002", BigDecimal.TEN, null)))
                .isInstanceOf(AccountInactiveException.class);

        assertThat(sender.getBalance()).isEqualByComparingTo("100.00");
    }

    // ---------- idempotency ----------

    private BankTransaction existing(String hash) {
        Account account = active(1L, 10L, "100000000001", "150.00");
        BankTransaction tx = new BankTransaction();
        tx.setReference("TXN-ORIGINAL");
        tx.setType(TransactionType.DEPOSIT);
        tx.setStatus(TransactionStatus.COMPLETED);
        tx.setAmount(new BigDecimal("50.00"));
        tx.setDestinationAccount(account);
        tx.setRequestHash(hash);
        return tx;
    }

    @Test
    void duplicateRequestReturnsOriginalResultWithoutTouchingBalances() {
        when(transactionRepository.findByRequestedByUserIdAndIdempotencyKey(1L, KEY))
                .thenReturn(Optional.of(existing(HASH)));

        TransactionResponse response = processor.deposit(owner, KEY, HASH,
                new DepositRequest(1L, new BigDecimal("50.00"), null));

        assertThat(response.reference()).isEqualTo("TXN-ORIGINAL");
        verifyNoInteractions(accountRepository, ledgerService);
        verify(transactionRepository, never()).saveAndFlush(any(BankTransaction.class));
    }

    @Test
    void reusingKeyForDifferentRequestIsRejected() {
        when(transactionRepository.findByRequestedByUserIdAndIdempotencyKey(1L, KEY))
                .thenReturn(Optional.of(existing("some-other-hash")));

        assertThatThrownBy(() -> processor.deposit(owner, KEY, HASH,
                new DepositRequest(1L, new BigDecimal("999.00"), null)))
                .isInstanceOf(IdempotencyConflictException.class);
        verifyNoInteractions(accountRepository, ledgerService);
    }
}
