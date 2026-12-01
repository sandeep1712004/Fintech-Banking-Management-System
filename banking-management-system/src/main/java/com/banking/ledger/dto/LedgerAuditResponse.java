package com.banking.ledger.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Result of the ledger integrity audit. Each list is capped at 100 rows. */
public record LedgerAuditResponse(
        boolean healthy,
        List<BalanceMismatch> balanceMismatches,
        List<UnbalancedTransfer> unbalancedTransfers,
        List<String> completedWithoutEntries,
        LocalDateTime auditedAt) {

    /** Account balance differs from SUM(credits) - SUM(debits). */
    public record BalanceMismatch(Long accountId, String accountNumber, BigDecimal accountBalance,
                                  BigDecimal ledgerBalance) {
    }

    public record UnbalancedTransfer(Long transactionId, String reference, BigDecimal debits, BigDecimal credits) {
    }
}
