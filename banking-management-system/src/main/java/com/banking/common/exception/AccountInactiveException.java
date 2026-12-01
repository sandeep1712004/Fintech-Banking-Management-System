package com.banking.common.exception;

import org.springframework.http.HttpStatus;

public class AccountInactiveException extends ApiException {

    public AccountInactiveException(String accountNumber) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "ACCOUNT_INACTIVE", "Account " + accountNumber + " is not active; financial transactions are not permitted");
    }
}
