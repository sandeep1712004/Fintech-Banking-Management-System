package com.banking.customer.controller;

import com.banking.common.response.ApiResponse;
import com.banking.customer.dto.request.RegisterCustomerRequest;
import com.banking.customer.dto.request.UpdateCustomerRequest;
import com.banking.customer.dto.request.UpdateCustomerStatusRequest;
import com.banking.customer.dto.response.CustomerResponse;
import com.banking.customer.service.CustomerService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers")
@Tag(name = "Customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new customer (public)")
    public ResponseEntity<ApiResponse<CustomerResponse>> register(@Valid @RequestBody RegisterCustomerRequest request) {
        CustomerResponse response = customerService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Customer registered successfully"));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a customer profile (owner or staff)")
    public ResponseEntity<ApiResponse<CustomerResponse>> get(@AuthenticationPrincipal CustomUserDetails caller,
                                                             @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(customerService.getCustomer(caller, id), "Customer retrieved"));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Update my customer profile (CUSTOMER, owner only)")
    public ResponseEntity<ApiResponse<CustomerResponse>> update(@AuthenticationPrincipal CustomUserDetails caller,
                                                                @PathVariable Long id,
                                                                @Valid @RequestBody UpdateCustomerRequest request) {
        return ResponseEntity.ok(ApiResponse.success(customerService.updateCustomer(caller, id, request),
                "Customer updated"));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Change customer status (ADMIN only)")
    public ResponseEntity<ApiResponse<CustomerResponse>> updateStatus(@PathVariable Long id,
                                                                      @Valid @RequestBody UpdateCustomerStatusRequest request) {
        return ResponseEntity.ok(ApiResponse.success(customerService.updateStatus(id, request.status()),
                "Customer status updated"));
    }
}
