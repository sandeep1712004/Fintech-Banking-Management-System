package com.banking.account.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record BalanceResponse(Long accountId, String accountNumber, BigDecimal balance, String currency,
                              LocalDateTime asOf) {
}
