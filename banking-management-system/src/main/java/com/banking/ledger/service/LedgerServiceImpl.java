package com.banking.ledger.service;

import com.banking.account.entity.Account;
import com.banking.common.enums.EntryType;
import com.banking.common.exception.LedgerImbalanceException;
import com.banking.ledger.dto.LedgerEntryResponse;
import com.banking.ledger.entity.TransactionEntry;
import com.banking.ledger.repository.TransactionEntryRepository;
import com.banking.transaction.entity.BankTransaction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class LedgerServiceImpl implements LedgerService {

    private final TransactionEntryRepository entryRepository;

    public LedgerServiceImpl(TransactionEntryRepository entryRepository) {
        this.entryRepository = entryRepository;
    }

    /**
     * Propagation.MANDATORY: ledger lines may only be written inside the caller's money-moving transaction.
     * Called outside one, Spring throws IllegalTransactionStateException, so an orphan ledger line cannot exist.
     */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public TransactionEntry recordEntry(BankTransaction transaction, Account account, EntryType type, BigDecimal amount) {
        TransactionEntry entry = new TransactionEntry();
        entry.setTransaction(transaction);
        entry.setAccount(account);
        entry.setEntryType(type);
        entry.setAmount(amount);
        entry.setBalanceAfter(account.getBalance());
        return entryRepository.save(entry);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void assertBalanced(BankTransaction transaction) {
        BigDecimal debits = orZero(entryRepository.sumAmount(transaction.getId(), EntryType.DEBIT));
        BigDecimal credits = orZero(entryRepository.sumAmount(transaction.getId(), EntryType.CREDIT));
        if (debits.compareTo(credits) != 0) {
            throw new LedgerImbalanceException(transaction.getReference());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerEntryResponse> getEntries(Long transactionId) {
        return entryRepository.findByTransactionIdOrderByIdAsc(transactionId).stream()
                .map(e -> new LedgerEntryResponse(e.getId(), e.getTransaction().getReference(),
                        e.getAccount().getAccountNumber(), e.getEntryType(), e.getAmount(),
                        e.getBalanceAfter(), e.getCreatedAt()))
                .toList();
    }

    private static BigDecimal orZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
