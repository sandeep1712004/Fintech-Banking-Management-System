package com.banking.beneficiary.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record BeneficiaryRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Pattern(regexp = "^\\d{9,18}$", message = "Account number must be 9-18 digits") String accountNumber,
        @NotBlank @Size(max = 100) String bankName,
        @NotBlank @Pattern(regexp = "^[A-Z]{4}0[A-Z0-9]{6}$", message = "IFSC code must look like ABCD0123456") String ifscCode) {
}
