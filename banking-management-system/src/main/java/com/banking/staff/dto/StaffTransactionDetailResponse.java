package com.banking.staff.dto;

import com.banking.ledger.dto.LedgerEntryResponse;
import com.banking.transaction.dto.TransactionResponse;

import java.util.List;

public record StaffTransactionDetailResponse(TransactionResponse transaction, List<LedgerEntryResponse> ledgerEntries) {
}
