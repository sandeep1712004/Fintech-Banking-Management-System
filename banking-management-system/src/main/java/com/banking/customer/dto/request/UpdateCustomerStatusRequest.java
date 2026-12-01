package com.banking.customer.dto.request;

import com.banking.common.enums.CustomerStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateCustomerStatusRequest(@NotNull CustomerStatus status) {
}
