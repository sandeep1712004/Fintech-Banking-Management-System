package com.banking.transaction.mapper;

import com.banking.common.enums.EntryType;
import com.banking.transaction.dto.TransactionResponse;
import com.banking.transaction.entity.BankTransaction;

public final class TransactionMapper {

    private TransactionMapper() {
    }

    public static TransactionResponse toResponse(BankTransaction t) {
        return toResponse(t, null);
    }

    public static TransactionResponse toResponse(BankTransaction t, Long perspectiveAccountId) {
        String source = t.getSourceAccount() == null ? null : t.getSourceAccount().getAccountNumber();
        String destination = t.getDestinationAccount() == null ? null : t.getDestinationAccount().getAccountNumber();
        EntryType direction = null;
        if (perspectiveAccountId != null) {
            boolean isSource = t.getSourceAccount() != null && perspectiveAccountId.equals(t.getSourceAccount().getId());
            direction = isSource ? EntryType.DEBIT : EntryType.CREDIT;
        }
        return new TransactionResponse(t.getId(), t.getReference(), t.getType(), t.getStatus(), t.getAmount(),
                source, destination, direction, t.getDescription(), t.getCreatedAt());
    }
}
