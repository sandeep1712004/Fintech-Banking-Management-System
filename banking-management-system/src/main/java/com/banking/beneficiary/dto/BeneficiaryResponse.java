package com.banking.beneficiary.dto;

import java.time.LocalDateTime;

public record BeneficiaryResponse(
        Long id,
        String name,
        String accountNumber,
        String bankName,
        String ifscCode,
        boolean active,
        LocalDateTime createdAt) {
}
