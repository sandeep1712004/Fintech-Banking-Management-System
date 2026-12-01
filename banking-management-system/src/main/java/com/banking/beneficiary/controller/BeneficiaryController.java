package com.banking.beneficiary.controller;

import com.banking.beneficiary.dto.BeneficiaryRequest;
import com.banking.beneficiary.dto.BeneficiaryResponse;
import com.banking.beneficiary.dto.UpdateBeneficiaryRequest;
import com.banking.beneficiary.service.BeneficiaryService;
import com.banking.common.response.ApiResponse;
import com.banking.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/beneficiaries")
@PreAuthorize("hasRole('CUSTOMER')")
@Tag(name = "Beneficiaries")
public class BeneficiaryController {

    private final BeneficiaryService beneficiaryService;

    public BeneficiaryController(BeneficiaryService beneficiaryService) {
        this.beneficiaryService = beneficiaryService;
    }

    @PostMapping
    @Operation(summary = "Add a beneficiary")
    public ResponseEntity<ApiResponse<BeneficiaryResponse>> add(@AuthenticationPrincipal CustomUserDetails caller,
                                                                @Valid @RequestBody BeneficiaryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(beneficiaryService.add(caller, request), "Beneficiary added"));
    }

    @GetMapping
    @Operation(summary = "List my active beneficiaries")
    public ResponseEntity<ApiResponse<List<BeneficiaryResponse>>> list(@AuthenticationPrincipal CustomUserDetails caller) {
        return ResponseEntity.ok(ApiResponse.success(beneficiaryService.list(caller), "Beneficiaries retrieved"));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one of my beneficiaries")
    public ResponseEntity<ApiResponse<BeneficiaryResponse>> get(@AuthenticationPrincipal CustomUserDetails caller,
                                                                @PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(beneficiaryService.get(caller, id), "Beneficiary retrieved"));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a beneficiary (name, bank, IFSC)")
    public ResponseEntity<ApiResponse<BeneficiaryResponse>> update(@AuthenticationPrincipal CustomUserDetails caller,
                                                                   @PathVariable Long id,
                                                                   @Valid @RequestBody UpdateBeneficiaryRequest request) {
        return ResponseEntity.ok(ApiResponse.success(beneficiaryService.update(caller, id, request), "Beneficiary updated"));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Deactivate a beneficiary (soft delete)")
    public ResponseEntity<ApiResponse<Void>> deactivate(@AuthenticationPrincipal CustomUserDetails caller,
                                                        @PathVariable Long id) {
        beneficiaryService.deactivate(caller, id);
        return ResponseEntity.ok(ApiResponse.success(null, "Beneficiary deactivated"));
    }
}
