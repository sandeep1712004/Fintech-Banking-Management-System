package com.banking.transaction.controller;

import com.banking.common.constants.AppConstants;
import com.banking.common.enums.TransactionType;
import com.banking.common.response.ApiResponse;
import com.banking.common.response.PageResponse;
import com.banking.security.CustomUserDetails;
import com.banking.transaction.dto.DepositRequest;
import com.banking.transaction.dto.TransactionResponse;
import com.banking.transaction.dto.TransferRequest;
import com.banking.transaction.dto.WithdrawRequest;
import com.banking.transaction.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/transactions")
@Tag(name = "Transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping("/deposit")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Deposit money (requires Idempotency-Key header)")
    public ResponseEntity<ApiResponse<TransactionResponse>> deposit(
            @AuthenticationPrincipal CustomUserDetails caller,
            @RequestHeader(AppConstants.IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody DepositRequest request) {
        return created(transactionService.deposit(caller, idempotencyKey, request), "Deposit successful");
    }

    @PostMapping("/withdraw")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Withdraw money (requires Idempotency-Key header)")
    public ResponseEntity<ApiResponse<TransactionResponse>> withdraw(
            @AuthenticationPrincipal CustomUserDetails caller,
            @RequestHeader(AppConstants.IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody WithdrawRequest request) {
        return created(transactionService.withdraw(caller, idempotencyKey, request), "Withdrawal successful");
    }

    @PostMapping("/transfer")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Transfer funds between accounts (requires Idempotency-Key header)")
    public ResponseEntity<ApiResponse<TransactionResponse>> transfer(
            @AuthenticationPrincipal CustomUserDetails caller,
            @RequestHeader(AppConstants.IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {
        return created(transactionService.transfer(caller, idempotencyKey, request), "Transfer successful");
    }

    @GetMapping("/{accountId}")
    @Operation(summary = "Transaction history / statement for an account (paginated, filterable)")
    public ResponseEntity<ApiResponse<PageResponse<TransactionResponse>>> history(
            @AuthenticationPrincipal CustomUserDetails caller,
            @PathVariable Long accountId,
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        PageResponse<TransactionResponse> result = transactionService.getHistory(
                caller, accountId, type, fromDate, toDate, page, size, sortBy, direction);
        return ResponseEntity.ok(ApiResponse.success(result, "Transactions retrieved"));
    }

    private ResponseEntity<ApiResponse<TransactionResponse>> created(TransactionResponse body, String message) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(body, message));
    }
}
