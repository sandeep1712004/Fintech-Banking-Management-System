package com.banking.transaction.validator;

import com.banking.common.exception.BadRequestException;
import org.springframework.stereotype.Component;

@Component
public class TransactionValidator {

    /** Idempotency keys must be 8-64 characters of letters, digits, dash or underscore (UUIDs are ideal). */
    public void validateIdempotencyKey(String key) {
        if (key == null || !key.matches("^[A-Za-z0-9_-]{8,64}$")) {
            throw new BadRequestException(
                    "Idempotency-Key header must be 8-64 characters (letters, digits, '-' or '_'); a UUID is recommended");
        }
    }
}
