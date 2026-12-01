package com.banking.admin.controller;

import com.banking.admin.dto.CreateStaffUserRequest;
import com.banking.admin.dto.SetUserEnabledRequest;
import com.banking.admin.service.AdminService;
import com.banking.common.response.ApiResponse;
import com.banking.ledger.dto.LedgerAuditResponse;
import com.banking.ledger.service.LedgerAuditService;
import com.banking.role.dto.UserResponse;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Administration (ADMIN only)")
public class AdminController {

    private final AdminService adminService;
    private final LedgerAuditService ledgerAuditService;

    public AdminController(AdminService adminService, LedgerAuditService ledgerAuditService) {
        this.adminService = adminService;
        this.ledgerAuditService = ledgerAuditService;
    }

    @PostMapping("/users")
    @Operation(summary = "Create an ADMIN or BANK_MANAGER user")
    public ResponseEntity<ApiResponse<UserResponse>> createStaffUser(@Valid @RequestBody CreateStaffUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(adminService.createStaffUser(request), "Staff user created"));
    }

    @PatchMapping("/users/{id}/enabled")
    @Operation(summary = "Enable or disable a user (blocks login and API access immediately)")
    public ResponseEntity<ApiResponse<UserResponse>> setEnabled(@AuthenticationPrincipal CustomUserDetails caller,
                                                                @PathVariable Long id,
                                                                @Valid @RequestBody SetUserEnabledRequest request) {
        UserResponse response = adminService.setUserEnabled(caller, id, request.enabled());
        return ResponseEntity.ok(ApiResponse.success(response, request.enabled() ? "User enabled" : "User disabled"));
    }

    @GetMapping("/audit/ledger")
    @Operation(summary = "Ledger integrity audit: balances vs ledger, unbalanced transfers, missing entries")
    public ResponseEntity<ApiResponse<LedgerAuditResponse>> auditLedger() {
        return ResponseEntity.ok(ApiResponse.success(ledgerAuditService.audit(), "Ledger audit completed"));
    }
}
