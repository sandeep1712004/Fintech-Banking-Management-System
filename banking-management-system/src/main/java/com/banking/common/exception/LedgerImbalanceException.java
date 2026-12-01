package com.banking.common.exception;

import org.springframework.http.HttpStatus;

public class LedgerImbalanceException extends ApiException {

    public LedgerImbalanceException(String reference) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, "LEDGER_IMBALANCE", "Ledger entries are not balanced for transaction " + reference);
    }
}
