package com.banking.authentication.controller;

import com.banking.authentication.dto.LoginRequest;
import com.banking.authentication.dto.LoginResponse;
import com.banking.authentication.service.AuthenticationService;
import com.banking.common.enums.RoleName;
import com.banking.common.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** One login endpoint per role: customers, admins and bank managers never share a login. */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication")
public class AuthController {

    private final AuthenticationService authenticationService;

    public AuthController(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @PostMapping("/login")
    @Operation(summary = "Customer login (public)")
    public ResponseEntity<ApiResponse<LoginResponse>> customerLogin(@Valid @RequestBody LoginRequest request) {
        return login(request, RoleName.CUSTOMER);
    }

    @PostMapping("/admin/login")
    @Operation(summary = "Admin login (public endpoint, ADMIN accounts only)")
    public ResponseEntity<ApiResponse<LoginResponse>> adminLogin(@Valid @RequestBody LoginRequest request) {
        return login(request, RoleName.ADMIN);
    }

    @PostMapping("/manager/login")
    @Operation(summary = "Bank manager login (public endpoint, BANK_MANAGER accounts only)")
    public ResponseEntity<ApiResponse<LoginResponse>> managerLogin(@Valid @RequestBody LoginRequest request) {
        return login(request, RoleName.BANK_MANAGER);
    }

    private ResponseEntity<ApiResponse<LoginResponse>> login(LoginRequest request, RoleName role) {
        return ResponseEntity.ok(ApiResponse.success(authenticationService.login(request, role), "Login successful"));
    }
}
