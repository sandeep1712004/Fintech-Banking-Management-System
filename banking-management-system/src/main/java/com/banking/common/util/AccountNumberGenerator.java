package com.banking.common.util;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/** Generates 12-digit account numbers ("10" + 10 random digits). Uniqueness is enforced by the DB unique index. */
@Component
public class AccountNumberGenerator {

    private final SecureRandom random = new SecureRandom();

    public String next() {
        StringBuilder sb = new StringBuilder("10");
        for (int i = 0; i < 10; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }
}
