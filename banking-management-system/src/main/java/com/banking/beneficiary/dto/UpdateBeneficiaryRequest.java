package com.banking.beneficiary.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The account number is immutable: to change it, deactivate the beneficiary and add a new one. */
public record UpdateBeneficiaryRequest(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 100) String bankName,
        @NotBlank @Pattern(regexp = "^[A-Z]{4}0[A-Z0-9]{6}$", message = "IFSC code must look like ABCD0123456") String ifscCode) {
}
