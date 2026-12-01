package com.banking.beneficiary.service;

import com.banking.beneficiary.dto.BeneficiaryRequest;
import com.banking.beneficiary.dto.BeneficiaryResponse;
import com.banking.beneficiary.dto.UpdateBeneficiaryRequest;
import com.banking.security.CustomUserDetails;

import java.util.List;

public interface BeneficiaryService {

    BeneficiaryResponse add(CustomUserDetails caller, BeneficiaryRequest request);

    List<BeneficiaryResponse> list(CustomUserDetails caller);

    BeneficiaryResponse get(CustomUserDetails caller, Long id);

    BeneficiaryResponse update(CustomUserDetails caller, Long id, UpdateBeneficiaryRequest request);

    void deactivate(CustomUserDetails caller, Long id);
}
