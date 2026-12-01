package com.banking.staff.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DashboardResponse(
        long totalCustomers,
        long activeCustomers,
        long inactiveCustomers,
        long suspendedCustomers,
        long totalAccounts,
        long activeAccounts,
        long inactiveAccounts,
        BigDecimal totalBalance,
        long transactionsToday,
        long depositsToday,
        long withdrawalsToday,
        long transfersToday,
        BigDecimal volumeToday,
        LocalDateTime generatedAt) {
}
