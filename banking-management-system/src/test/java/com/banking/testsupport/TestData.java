package com.banking.testsupport;

import com.banking.account.entity.Account;
import com.banking.common.enums.AccountStatus;
import com.banking.common.enums.AccountType;
import com.banking.common.enums.RoleName;
import com.banking.security.CustomUserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

/** Small builders shared by the unit tests. */
public final class TestData {

    private TestData() {
    }

    public static CustomUserDetails customerCaller(long userId, long customerId) {
        return new CustomUserDetails(userId, "user" + userId + "@test.com", "hash", RoleName.CUSTOMER, customerId, true);
    }

    public static CustomUserDetails staffCaller() {
        return new CustomUserDetails(900L, "admin@test.com", "hash", RoleName.ADMIN, null, true);
    }

    public static Account account(long id, long customerId, String number, String balance, AccountStatus status) {
        Account account = new Account();
        ReflectionTestUtils.setField(account, "id", id);
        ReflectionTestUtils.setField(account, "customerId", customerId);
        ReflectionTestUtils.setField(account, "balance", new BigDecimal(balance));
        account.setAccountNumber(number);
        account.setAccountType(AccountType.SAVINGS);
        account.setStatus(status);
        return account;
    }
}
