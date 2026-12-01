package com.banking.transaction.service;

import com.banking.account.entity.Account;
import com.banking.account.repository.AccountRepository;
import com.banking.account.validator.AccountAccessValidator;
import com.banking.common.enums.EntryType;
import com.banking.common.enums.TransactionStatus;
import com.banking.common.enums.TransactionType;
import com.banking.common.exception.IdempotencyConflictException;
import com.banking.common.exception.InvalidTransactionException;
import com.banking.common.exception.ResourceNotFoundException;
import com.banking.common.util.ReferenceGenerator;
import com.banking.ledger.service.LedgerService;
import com.banking.security.CustomUserDetails;
import com.banking.transaction.dto.DepositRequest;
import com.banking.transaction.dto.TransactionResponse;
import com.banking.transaction.dto.TransferRequest;
import com.banking.transaction.dto.WithdrawRequest;
import com.banking.transaction.entity.BankTransaction;
import com.banking.transaction.mapper.TransactionMapper;
import com.banking.transaction.repository.BankTransactionRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * The ONLY place where balances change. Every public method is ONE database transaction:
 * balance updates, the transaction row and all ledger entries commit together or roll back together.
 *
 * Concurrency design:
 *  1. Account rows are locked with SELECT ... FOR UPDATE (pessimistic) before they are read for a decision.
 *  2. Transfers lock both accounts in ascending id order, so two opposite transfers cannot deadlock.
 *  3. The idempotency key is claimed by INSERT into a unique index; concurrent duplicates lose on that index.
 *  4. READ_COMMITTED isolation avoids InnoDB gap locks (fewer deadlocks); correctness comes from the row locks.
 */
@Component
public class TransactionProcessor {

    private final AccountRepository accountRepository;
    private final BankTransactionRepository transactionRepository;
    private final LedgerService ledgerService;
    private final AccountAccessValidator accessValidator;
    private final ReferenceGenerator referenceGenerator;

    public TransactionProcessor(AccountRepository accountRepository,
                                BankTransactionRepository transactionRepository,
                                LedgerService ledgerService,
                                AccountAccessValidator accessValidator,
                                ReferenceGenerator referenceGenerator) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerService = ledgerService;
        this.accessValidator = accessValidator;
        this.referenceGenerator = referenceGenerator;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TransactionResponse deposit(CustomUserDetails caller, String key, String hash, DepositRequest request) {
        BigDecimal amount = normalize(request.amount());
        Optional<BankTransaction> existing = findExisting(caller, key);
        if (existing.isPresent()) {
            return replay(existing.get(), hash);
        }

        Account account = lockAccount(request.accountId());
        accessValidator.assertCanAccess(caller, account);
        accessValidator.assertActive(account);

        BankTransaction tx = open(caller, key, hash, TransactionType.DEPOSIT, amount, null, account, request.description());
        account.credit(amount);
        ledgerService.recordEntry(tx, account, EntryType.CREDIT, amount);
        return complete(tx);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TransactionResponse withdraw(CustomUserDetails caller, String key, String hash, WithdrawRequest request) {
        BigDecimal amount = normalize(request.amount());
        Optional<BankTransaction> existing = findExisting(caller, key);
        if (existing.isPresent()) {
            return replay(existing.get(), hash);
        }

        Account account = lockAccount(request.accountId());
        accessValidator.assertCanAccess(caller, account);
        accessValidator.assertActive(account);

        account.debit(amount); // throws InsufficientBalanceException -> whole transaction rolls back
        BankTransaction tx = open(caller, key, hash, TransactionType.WITHDRAWAL, amount, account, null, request.description());
        ledgerService.recordEntry(tx, account, EntryType.DEBIT, amount);
        return complete(tx);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TransactionResponse transfer(CustomUserDetails caller, String key, String hash, TransferRequest request) {
        BigDecimal amount = normalize(request.amount());
        Optional<BankTransaction> existing = findExisting(caller, key);
        if (existing.isPresent()) {
            return replay(existing.get(), hash);
        }

        Long sourceId = request.sourceAccountId();
        Long destinationId = accountRepository.findIdByAccountNumber(request.destinationAccountNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Destination account", request.destinationAccountNumber()));
        if (sourceId.equals(destinationId)) {
            throw new InvalidTransactionException("Sender and receiver accounts cannot be the same");
        }

        // Lock in a global order (lowest id first) to rule out deadlocks between opposite transfers.
        boolean sourceFirst = sourceId < destinationId;
        Account first = lockAccount(sourceFirst ? sourceId : destinationId);
        Account second = lockAccount(sourceFirst ? destinationId : sourceId);
        Account source = sourceFirst ? first : second;
        Account destination = sourceFirst ? second : first;

        accessValidator.assertCanAccess(caller, source);
        accessValidator.assertActive(source);
        accessValidator.assertActive(destination);

        source.debit(amount);
        destination.credit(amount);

        BankTransaction tx = open(caller, key, hash, TransactionType.TRANSFER, amount, source, destination, request.description());
        ledgerService.recordEntry(tx, source, EntryType.DEBIT, amount);
        ledgerService.recordEntry(tx, destination, EntryType.CREDIT, amount);
        ledgerService.assertBalanced(tx); // rule 13: unbalanced ledger => exception => rollback
        return complete(tx);
    }

    private Optional<BankTransaction> findExisting(CustomUserDetails caller, String key) {
        return transactionRepository.findByRequestedByUserIdAndIdempotencyKey(caller.getUserId(), key);
    }

    /** Safe retry: same key + same request returns the original result; same key + different request is rejected. */
    private TransactionResponse replay(BankTransaction existing, String hash) {
        if (!hash.equals(existing.getRequestHash())) {
            throw new IdempotencyConflictException();
        }
        return TransactionMapper.toResponse(existing);
    }

    private Account lockAccount(Long accountId) {
        return accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account", accountId));
    }

    /** Inserts the PENDING transaction immediately (flush) which also claims the idempotency key. */
    private BankTransaction open(CustomUserDetails caller, String key, String hash, TransactionType type,
                                 BigDecimal amount, Account source, Account destination, String description) {
        BankTransaction tx = new BankTransaction();
        tx.setReference(referenceGenerator.next());
        tx.setIdempotencyKey(key);
        tx.setRequestHash(hash);
        tx.setRequestedByUserId(caller.getUserId());
        tx.setType(type);
        tx.setStatus(TransactionStatus.PENDING);
        tx.setAmount(amount);
        tx.setSourceAccount(source);
        tx.setDestinationAccount(destination);
        tx.setDescription(description == null || description.isBlank() ? null : description.trim());
        return transactionRepository.saveAndFlush(tx);
    }

    private TransactionResponse complete(BankTransaction tx) {
        tx.setStatus(TransactionStatus.COMPLETED);
        return TransactionMapper.toResponse(tx);
    }

    /** Rules 1 and 2 (defence in depth: the DTO validation and the DB CHECK constraint enforce them too). */
    private static BigDecimal normalize(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidTransactionException("Amount must be greater than zero");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new InvalidTransactionException("Amount cannot have more than 2 decimal places");
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }
}
