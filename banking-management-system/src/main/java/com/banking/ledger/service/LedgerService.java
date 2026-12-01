package com.banking.ledger.service;

import com.banking.account.entity.Account;
import com.banking.common.enums.EntryType;
import com.banking.ledger.dto.LedgerEntryResponse;
import com.banking.ledger.entity.TransactionEntry;
import com.banking.transaction.entity.BankTransaction;

import java.math.BigDecimal;
import java.util.List;

public interface LedgerService {

    /** Must be called AFTER the account balance was updated: balanceAfter snapshots the new balance. */
    TransactionEntry recordEntry(BankTransaction transaction, Account account, EntryType type, BigDecimal amount);

    /** Throws LedgerImbalanceException (=> rollback) unless total debits equal total credits. */
    void assertBalanced(BankTransaction transaction);

    List<LedgerEntryResponse> getEntries(Long transactionId);
}
