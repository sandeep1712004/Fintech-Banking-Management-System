package com.banking.transaction.service;

import com.banking.account.entity.Account;
import com.banking.account.repository.AccountRepository;
import com.banking.account.validator.AccountAccessValidator;
import com.banking.common.constants.AppConstants;
import com.banking.common.enums.TransactionType;
import com.banking.common.exception.BadRequestException;
import com.banking.common.exception.IdempotencyConflictException;
import com.banking.common.exception.ResourceNotFoundException;
import com.banking.common.response.PageResponse;
import com.banking.common.util.RequestFingerprint;
import com.banking.security.CustomUserDetails;
import com.banking.transaction.dto.DepositRequest;
import com.banking.transaction.dto.TransactionResponse;
import com.banking.transaction.dto.TransferRequest;
import com.banking.transaction.dto.WithdrawRequest;
import com.banking.transaction.entity.BankTransaction;
import com.banking.transaction.mapper.TransactionMapper;
import com.banking.transaction.repository.BankTransactionRepository;
import com.banking.transaction.validator.TransactionValidator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Deliberately NOT @Transactional at class level. The money-moving work runs inside
 * {@link TransactionProcessor}'s own transaction; this facade sits OUTSIDE it so that, when two requests
 * race on the same Idempotency-Key and the loser's transaction rolls back on the unique index,
 * the loser can then look up the winner's committed result and return it (safe retry).
 */
@Service
public class TransactionServiceImpl implements TransactionService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("createdAt", "amount", "type", "status");

    private final TransactionProcessor processor;
    private final BankTransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final AccountAccessValidator accessValidator;
    private final TransactionValidator transactionValidator;

    public TransactionServiceImpl(TransactionProcessor processor, BankTransactionRepository transactionRepository,
                                  AccountRepository accountRepository, AccountAccessValidator accessValidator,
                                  TransactionValidator transactionValidator) {
        this.processor = processor;
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.accessValidator = accessValidator;
        this.transactionValidator = transactionValidator;
    }

    @Override
    public TransactionResponse deposit(CustomUserDetails caller, String idempotencyKey, DepositRequest request) {
        transactionValidator.validateIdempotencyKey(idempotencyKey);
        String hash = RequestFingerprint.of(TransactionType.DEPOSIT, request.accountId(), request.amount());
        return execute(caller, idempotencyKey, hash, () -> processor.deposit(caller, idempotencyKey, hash, request));
    }

    @Override
    public TransactionResponse withdraw(CustomUserDetails caller, String idempotencyKey, WithdrawRequest request) {
        transactionValidator.validateIdempotencyKey(idempotencyKey);
        String hash = RequestFingerprint.of(TransactionType.WITHDRAWAL, request.accountId(), request.amount());
        return execute(caller, idempotencyKey, hash, () -> processor.withdraw(caller, idempotencyKey, hash, request));
    }

    @Override
    public TransactionResponse transfer(CustomUserDetails caller, String idempotencyKey, TransferRequest request) {
        transactionValidator.validateIdempotencyKey(idempotencyKey);
        String hash = RequestFingerprint.of(TransactionType.TRANSFER, request.sourceAccountId(),
                request.destinationAccountNumber(), request.amount());
        return execute(caller, idempotencyKey, hash, () -> processor.transfer(caller, idempotencyKey, hash, request));
    }

    private TransactionResponse execute(CustomUserDetails caller, String key, String hash,
                                        Supplier<TransactionResponse> operation) {
        try {
            return operation.get();
        } catch (DataIntegrityViolationException ex) {
            // Possible concurrent duplicate: another request with the same key committed first.
            BankTransaction winner = transactionRepository
                    .findByRequestedByUserIdAndIdempotencyKey(caller.getUserId(), key)
                    .orElseThrow(() -> ex);
            if (!hash.equals(winner.getRequestHash())) {
                throw new IdempotencyConflictException();
            }
            return TransactionMapper.toResponse(winner);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> getHistory(CustomUserDetails caller, Long accountId,
                                                        TransactionType type, LocalDate fromDate, LocalDate toDate,
                                                        int page, int size, String sortBy, String direction) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account", accountId));
        accessValidator.assertCanAccess(caller, account);

        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new BadRequestException("fromDate must not be after toDate");
        }
        if (!SORTABLE_FIELDS.contains(sortBy)) {
            throw new BadRequestException("sortBy must be one of " + SORTABLE_FIELDS);
        }
        Sort.Direction sortDirection = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), AppConstants.MAX_PAGE_SIZE),
                Sort.by(sortDirection, sortBy).and(Sort.by(sortDirection, "id"))); // id = stable tie-breaker

        LocalDateTime from = fromDate == null ? LocalDateTime.of(1970, 1, 1, 0, 0) : fromDate.atStartOfDay();
        LocalDateTime to = toDate == null ? LocalDateTime.now().plusDays(1) : toDate.plusDays(1).atStartOfDay();

        Page<BankTransaction> result = type == null
                ? transactionRepository.findHistory(accountId, from, to, pageable)
                : transactionRepository.findHistoryByType(accountId, type, from, to, pageable);
        return PageResponse.of(result.map(t -> TransactionMapper.toResponse(t, accountId)));
    }
}
