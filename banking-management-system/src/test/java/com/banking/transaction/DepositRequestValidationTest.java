package com.banking.transaction;

import com.banking.transaction.dto.DepositRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class DepositRequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void init() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void close() {
        factory.close();
    }

    @Test
    void positiveAmountIsValid() {
        assertThat(validator.validate(new DepositRequest(1L, new BigDecimal("100.50"), "salary"))).isEmpty();
    }

    @Test
    void negativeAmountIsRejected() {
        assertThat(validator.validate(new DepositRequest(1L, new BigDecimal("-10.00"), null))).isNotEmpty();
    }

    @Test
    void zeroAmountIsRejected() {
        assertThat(validator.validate(new DepositRequest(1L, BigDecimal.ZERO, null))).isNotEmpty();
    }

    @Test
    void moreThanTwoDecimalsIsRejected() {
        assertThat(validator.validate(new DepositRequest(1L, new BigDecimal("10.555"), null))).isNotEmpty();
    }

    @Test
    void missingAccountIsRejected() {
        assertThat(validator.validate(new DepositRequest(null, new BigDecimal("10.00"), null))).isNotEmpty();
    }
}
