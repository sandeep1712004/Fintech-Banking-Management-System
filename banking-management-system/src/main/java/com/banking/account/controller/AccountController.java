package com.banking.account.controller;

import com.banking.account.dto.AccountResponse;
import com.banking.account.dto.BalanceResponse;
import com.banking.account.dto.CreateAccountRequest;
import com.banking.account.service.AccountService;
import com.banking.common.response.ApiResponse;
import com.banking.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/accounts")
@Tag(name = "Accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Open a bank account (CUSTOMER)")
    public ResponseEntity<ApiResponse<AccountResponse>> create(@AuthenticationPrincipal CustomUserDetails caller,
                                                               @Valid @RequestBody CreateAccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(accountService.createAccount(caller, request), "Account created"));
    }

    @GetMapping
    @Operation(summary = "List accounts (customers: own accounts; staff: pass ?customerId=)")
    public ResponseEntity<ApiResponse<List<AccountResponse>>> list(@AuthenticationPrincipal CustomUserDetails caller,
                                                                   @RequestParam(required = false) Long customerId) {
        return ResponseEntity.ok(ApiResponse.success(accountService.listAccounts(caller, customerId), "Accounts retrieved"));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get account details (owner or staff)")
    public ResponseEntity<ApiResponse<AccountResponse>> get(@AuthenticationPrincipal CustomUserDetails caller,
                                                            @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(accountService.getAccount(caller, id), "Account retrieved"));
    }

    @GetMapping("/{id}/balance")
    @Operation(summary = "Balance enquiry (owner or staff)")
    public ResponseEntity<ApiResponse<BalanceResponse>> balance(@AuthenticationPrincipal CustomUserDetails caller,
                                                                @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(accountService.getBalance(caller, id), "Balance retrieved"));
    }

    @PatchMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Activate an account (ADMIN only)")
    public ResponseEntity<ApiResponse<AccountResponse>> activate(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(accountService.activate(id), "Account activated"));
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Deactivate an account (ADMIN only)")
    public ResponseEntity<ApiResponse<AccountResponse>> deactivate(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(accountService.deactivate(id), "Account deactivated"));
    }
}
