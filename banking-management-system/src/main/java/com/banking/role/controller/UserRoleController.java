package com.banking.role.controller;

import com.banking.common.response.ApiResponse;
import com.banking.common.response.PageResponse;
import com.banking.role.dto.ChangeRoleRequest;
import com.banking.role.dto.UserResponse;
import com.banking.role.service.UserRoleService;
import com.banking.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "User roles (ADMIN only)")
public class UserRoleController {

    private final UserRoleService userRoleService;

    public UserRoleController(UserRoleService userRoleService) {
        this.userRoleService = userRoleService;
    }

    @GetMapping
    @Operation(summary = "List users (find a user's id); optional ?email= partial match")
    public ResponseEntity<ApiResponse<PageResponse<UserResponse>>> list(
            @RequestParam(required = false) String email,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(userRoleService.listUsers(email, page, size), "Users retrieved"));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one user")
    public ResponseEntity<ApiResponse<UserResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(userRoleService.getUser(id), "User retrieved"));
    }

    @PatchMapping("/{id}/role")
    @Operation(summary = "Change a user's role: ADMIN, BANK_MANAGER or CUSTOMER")
    public ResponseEntity<ApiResponse<UserResponse>> changeRole(@AuthenticationPrincipal CustomUserDetails caller,
                                                                @PathVariable Long id,
                                                                @Valid @RequestBody ChangeRoleRequest request) {
        return ResponseEntity.ok(ApiResponse.success(userRoleService.changeRole(caller, id, request.role()),
                "User role updated"));
    }
}
