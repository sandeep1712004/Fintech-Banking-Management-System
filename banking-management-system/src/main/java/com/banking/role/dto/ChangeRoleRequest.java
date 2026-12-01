package com.banking.role.dto;

import com.banking.common.enums.RoleName;
import jakarta.validation.constraints.NotNull;

public record ChangeRoleRequest(@NotNull RoleName role) {
}
