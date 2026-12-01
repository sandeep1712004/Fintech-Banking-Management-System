package com.banking.staff.controller;

import com.banking.account.dto.AccountResponse;
import com.banking.common.enums.AccountStatus;
import com.banking.common.enums.AccountType;
import com.banking.common.enums.CustomerStatus;
import com.banking.common.enums.TransactionStatus;
import com.banking.common.enums.TransactionType;
import com.banking.common.response.ApiResponse;
import com.banking.common.response.PageResponse;
import com.banking.customer.dto.response.CustomerResponse;
import com.banking.staff.dto.DashboardResponse;
import com.banking.staff.dto.StaffTransactionDetailResponse;
import com.banking.staff.service.StaffService;
import com.banking.transaction.dto.TransactionResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/staff")
@PreAuthorize("hasAnyRole('ADMIN','BANK_MANAGER')")
@Tag(name = "Staff operations (ADMIN / BANK_MANAGER)")
public class StaffController {

    private final StaffService staffService;

    public StaffController(StaffService staffService) {
        this.staffService = staffService;
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Bank-wide counts, total balance and today's transaction activity")
    public ResponseEntity<ApiResponse<DashboardResponse>> dashboard() {
        return ResponseEntity.ok(ApiResponse.success(staffService.dashboard(), "Dashboard retrieved"));
    }

    @GetMapping("/customers")
    @Operation(summary = "Search customers by name/email/mobile and status")
    public ResponseEntity<ApiResponse<PageResponse<CustomerResponse>>> customers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) CustomerStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                staffService.searchCustomers(search, status, page, size), "Customers retrieved"));
    }

    @GetMapping("/accounts")
    @Operation(summary = "Search all accounts by status, type or customer")
    public ResponseEntity<ApiResponse<PageResponse<AccountResponse>>> accounts(
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false) AccountType type,
            @RequestParam(required = false) Long customerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                staffService.searchAccounts(status, type, customerId, page, size), "Accounts retrieved"));
    }

    @GetMapping("/transactions")
    @Operation(summary = "Search all transactions (type, status, account number, dates, amount range)")
    public ResponseEntity<ApiResponse<PageResponse<TransactionResponse>>> transactions(
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) String accountNumber,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(staffService.searchTransactions(
                type, status, accountNumber, fromDate, toDate, minAmount, maxAmount, page, size),
                "Transactions retrieved"));
    }

    @GetMapping("/transactions/reference/{reference}")
    @Operation(summary = "Look up one transaction by its reference, including its ledger entries")
    public ResponseEntity<ApiResponse<StaffTransactionDetailResponse>> byReference(@PathVariable String reference) {
        return ResponseEntity.ok(ApiResponse.success(staffService.getTransactionByReference(reference),
                "Transaction retrieved"));
    }
}
