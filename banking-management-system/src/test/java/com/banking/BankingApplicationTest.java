package com.banking;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import static org.assertj.core.api.Assertions.assertThat;

class BankingApplicationTest {

    @Test
    void mainClassIsSpringBootApplication() {
        assertThat(BankingApplication.class.isAnnotationPresent(SpringBootApplication.class)).isTrue();
    }
}
