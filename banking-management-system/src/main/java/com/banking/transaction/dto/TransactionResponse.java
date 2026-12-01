package com.banking.transaction.dto;

import com.banking.common.enums.EntryType;
import com.banking.common.enums.TransactionStatus;
import com.banking.common.enums.TransactionType;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** direction is only present in history responses: DEBIT/CREDIT from the viewpoint of the requested account. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TransactionResponse(
        Long id,
        String reference,
        TransactionType type,
        TransactionStatus status,
        BigDecimal amount,
        String sourceAccountNumber,
        String destinationAccountNumber,
        EntryType direction,
        String description,
        LocalDateTime createdAt) {
}
