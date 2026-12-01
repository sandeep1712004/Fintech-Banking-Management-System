package com.banking.ledger.dto;

import com.banking.common.enums.EntryType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record LedgerEntryResponse(
        Long id,
        String transactionReference,
        String accountNumber,
        EntryType entryType,
        BigDecimal amount,
        BigDecimal balanceAfter,
        LocalDateTime createdAt) {
}
