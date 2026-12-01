package com.banking.beneficiary.mapper;

import com.banking.beneficiary.dto.BeneficiaryResponse;
import com.banking.beneficiary.entity.Beneficiary;

public final class BeneficiaryMapper {

    private BeneficiaryMapper() {
    }

    public static BeneficiaryResponse toResponse(Beneficiary b) {
        return new BeneficiaryResponse(b.getId(), b.getName(), b.getAccountNumber(), b.getBankName(),
                b.getIfscCode(), b.isActive(), b.getCreatedAt());
    }
}
