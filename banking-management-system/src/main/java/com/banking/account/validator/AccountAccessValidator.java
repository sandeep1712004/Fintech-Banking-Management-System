package com.banking.account.validator;

import com.banking.account.entity.Account;
import com.banking.common.exception.AccountInactiveException;
import com.banking.common.exception.UnauthorizedAccessException;
import com.banking.security.CustomUserDetails;
import org.springframework.stereotype.Component;

/** Central place for the two checks every account operation needs: ownership and active status. */
@Component
public class AccountAccessValidator {

    /** Rule 15: customers must not access other customers' accounts. Staff may access any account. */
    public void assertCanAccess(CustomUserDetails caller, Account account) {
        if (caller.isStaff()) {
            return;
        }
        if (caller.getCustomerId() == null || !caller.getCustomerId().equals(account.getCustomerId())) {
            throw new UnauthorizedAccessException("You are not allowed to access this account");
        }
    }

    /** Rule 4: inactive accounts cannot perform financial transactions. */
    public void assertActive(Account account) {
        if (!account.isActive()) {
            throw new AccountInactiveException(account.getAccountNumber());
        }
    }
}
