package com.banking.admin.dto;

import com.banking.common.enums.RoleName;
import com.banking.common.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** role must be ADMIN or BANK_MANAGER; customers register themselves. */
public record CreateStaffUserRequest(
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank @StrongPassword String password,
        @NotNull RoleName role) {
}
