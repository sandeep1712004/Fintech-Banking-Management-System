package com.banking.integration;

import com.banking.account.dto.AccountResponse;
import com.banking.account.dto.CreateAccountRequest;
import com.banking.account.repository.AccountRepository;
import com.banking.account.service.AccountService;
import com.banking.common.enums.AccountType;
import com.banking.common.enums.EntryType;
import com.banking.common.enums.RoleName;
import com.banking.common.exception.AccountInactiveException;
import com.banking.common.exception.IdempotencyConflictException;
import com.banking.common.exception.InsufficientBalanceException;
import com.banking.common.exception.UnauthorizedAccessException;
import com.banking.customer.dto.request.RegisterCustomerRequest;
import com.banking.customer.repository.UserRepository;
import com.banking.customer.service.CustomerService;
import com.banking.ledger.entity.TransactionEntry;
import com.banking.ledger.repository.TransactionEntryRepository;
import com.banking.security.CustomUserDetails;
import com.banking.transaction.dto.DepositRequest;
import com.banking.transaction.dto.TransactionResponse;
import com.banking.transaction.dto.TransferRequest;
import com.banking.transaction.dto.WithdrawRequest;
import com.banking.transaction.repository.BankTransactionRepository;
import com.banking.transaction.service.TransactionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** End-to-end service tests against real MySQL: rollback, locking, idempotency, ledger balance. */
class BankingFlowIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired
    private CustomerService customerService;
    @Autowired
    private AccountService accountService;
    @Autowired
    private TransactionService transactionService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private BankTransactionRepository transactionRepository;
    @Autowired
    private TransactionEntryRepository entryRepository;

    private record Fixture(CustomUserDetails caller, AccountResponse account) {
    }

    private static String key() {
        return UUID.randomUUID().toString();
    }

    private Fixture newCustomerWithAccount(String openingDeposit) {
        String email = "it-" + UUID.randomUUID() + "@test.com";
        String mobile = "9" + String.format("%09d", ThreadLocalRandom.current().nextLong(1_000_000_000L));
        customerService.register(new RegisterCustomerRequest("Test", "User", email, mobile,
                LocalDate.of(1995, 1, 1), "Chennai", "Password@123"));
        CustomUserDetails caller = CustomUserDetails.from(
                userRepository.findByEmailWithRoleAndCustomer(email).orElseThrow());
        AccountResponse account = accountService.createAccount(caller, new CreateAccountRequest(null, AccountType.SAVINGS));
        if (openingDeposit != null) {
            transactionService.deposit(caller, key(), new DepositRequest(account.id(), new BigDecimal(openingDeposit), "seed"));
        }
        return new Fixture(caller, account);
    }

    private BigDecimal balanceOf(Long accountId) {
        return accountRepository.findById(accountId).orElseThrow().getBalance();
    }

    @Test
    void transferMovesMoneyAndKeepsLedgerBalanced() {
        Fixture sender = newCustomerWithAccount("50000.00");
        Fixture receiver = newCustomerWithAccount("20000.00");

        TransactionResponse response = transactionService.transfer(sender.caller(), key(),
                new TransferRequest(sender.account().id(), receiver.account().accountNumber(),
                        new BigDecimal("10000.00"), "rent"));

        assertThat(balanceOf(sender.account().id())).isEqualByComparingTo("40000.00");
        assertThat(balanceOf(receiver.account().id())).isEqualByComparingTo("30000.00");

        List<TransactionEntry> entries = entryRepository.findByTransactionIdOrderByIdAsc(response.id());
        assertThat(entries).hasSize(2);
        BigDecimal debits = entries.stream().filter(e -> e.getEntryType() == EntryType.DEBIT)
                .map(TransactionEntry::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal credits = entries.stream().filter(e -> e.getEntryType() == EntryType.CREDIT)
                .map(TransactionEntry::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(debits).isEqualByComparingTo("10000.00");
        assertThat(credits).isEqualByComparingTo(debits);
    }

    @Test
    void failedTransferRollsBackEverything() {
        Fixture sender = newCustomerWithAccount("100.00");
        Fixture receiver = newCustomerWithAccount("20.00");
        String idempotencyKey = key();

        assertThatThrownBy(() -> transactionService.transfer(sender.caller(), idempotencyKey,
                new TransferRequest(sender.account().id(), receiver.account().accountNumber(),
                        new BigDecimal("500.00"), null)))
                .isInstanceOf(InsufficientBalanceException.class);

        assertThat(balanceOf(sender.account().id())).isEqualByComparingTo("100.00");
        assertThat(balanceOf(receiver.account().id())).isEqualByComparingTo("20.00");
        assertThat(transactionRepository.findByRequestedByUserIdAndIdempotencyKey(
                sender.caller().getUserId(), idempotencyKey)).isEmpty();
    }

    @Test
    void concurrentWithdrawalsNeverCreateNegativeBalance() throws Exception {
        Fixture owner = newCustomerWithAccount("100.00");
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            Callable<String> task = () -> {
                start.await();
                try {
                    transactionService.withdraw(owner.caller(), key(),
                            new WithdrawRequest(owner.account().id(), new BigDecimal("30.00"), null));
                    return "OK";
                } catch (InsufficientBalanceException e) {
                    return "INSUFFICIENT";
                }
            };
            results.add(pool.submit(task));
        }
        start.countDown();

        int ok = 0;
        int insufficient = 0;
        for (Future<String> f : results) {
            String r = f.get();
            if ("OK".equals(r)) {
                ok++;
            } else {
                insufficient++;
            }
        }
        pool.shutdown();

        assertThat(ok).isEqualTo(3);                 // 100 / 30 = 3 withdrawals fit
        assertThat(insufficient).isEqualTo(threads - 3);
        assertThat(balanceOf(owner.account().id())).isEqualByComparingTo("10.00");
    }

    @Test
    void concurrentDuplicateIdempotencyKeysProcessOnlyOnce() throws Exception {
        Fixture owner = newCustomerWithAccount("100.00");
        String sharedKey = key();
        int threads = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<TransactionResponse>> results = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return transactionService.deposit(owner.caller(), sharedKey,
                        new DepositRequest(owner.account().id(), new BigDecimal("25.00"), null));
            }));
        }
        start.countDown();

        String reference = null;
        for (Future<TransactionResponse> f : results) {
            TransactionResponse r = f.get();
            if (reference == null) {
                reference = r.reference();
            }
            assertThat(r.reference()).isEqualTo(reference); // every caller sees the same transaction
        }
        pool.shutdown();

        assertThat(balanceOf(owner.account().id())).isEqualByComparingTo("125.00"); // credited exactly once
    }

    @Test
    void sequentialRetryReturnsOriginalResult() {
        Fixture owner = newCustomerWithAccount("100.00");
        String idempotencyKey = key();
        DepositRequest request = new DepositRequest(owner.account().id(), new BigDecimal("40.00"), null);

        TransactionResponse first = transactionService.deposit(owner.caller(), idempotencyKey, request);
        TransactionResponse second = transactionService.deposit(owner.caller(), idempotencyKey, request);

        assertThat(second.reference()).isEqualTo(first.reference());
        assertThat(balanceOf(owner.account().id())).isEqualByComparingTo("140.00");
    }

    @Test
    void reusingKeyWithDifferentAmountIsRejected() {
        Fixture owner = newCustomerWithAccount("100.00");
        String idempotencyKey = key();
        transactionService.deposit(owner.caller(), idempotencyKey,
                new DepositRequest(owner.account().id(), new BigDecimal("40.00"), null));

        assertThatThrownBy(() -> transactionService.deposit(owner.caller(), idempotencyKey,
                new DepositRequest(owner.account().id(), new BigDecimal("41.00"), null)))
                .isInstanceOf(IdempotencyConflictException.class);
    }

    @Test
    void inactiveAccountCannotTransact() {
        Fixture owner = newCustomerWithAccount("100.00");
        accountService.deactivate(owner.account().id());

        assertThatThrownBy(() -> transactionService.deposit(owner.caller(), key(),
                new DepositRequest(owner.account().id(), new BigDecimal("10.00"), null)))
                .isInstanceOf(AccountInactiveException.class);
        assertThat(balanceOf(owner.account().id())).isEqualByComparingTo("100.00");
    }

    @Test
    void customerCannotTouchAnotherCustomersAccount() {
        Fixture alice = newCustomerWithAccount("100.00");
        Fixture bob = newCustomerWithAccount("100.00");

        assertThatThrownBy(() -> accountService.getBalance(bob.caller(), alice.account().id()))
                .isInstanceOf(UnauthorizedAccessException.class);
        assertThatThrownBy(() -> transactionService.withdraw(bob.caller(), key(),
                new WithdrawRequest(alice.account().id(), new BigDecimal("10.00"), null)))
                .isInstanceOf(UnauthorizedAccessException.class);
        assertThat(balanceOf(alice.account().id())).isEqualByComparingTo("100.00");
    }

    @Test
    void staffCallerIsRecognisedAsStaff() {
        CustomUserDetails admin = new CustomUserDetails(-1L, "x@test.com", "h", RoleName.ADMIN, null, true);
        assertThat(admin.isStaff()).isTrue();
    }
}
