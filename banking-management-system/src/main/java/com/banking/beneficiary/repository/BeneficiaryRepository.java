package com.banking.beneficiary.repository;

import com.banking.beneficiary.entity.Beneficiary;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BeneficiaryRepository extends JpaRepository<Beneficiary, Long> {

    List<Beneficiary> findByCustomerIdAndActiveTrueOrderByIdDesc(Long customerId);

    /** Ownership is part of the query: another customer's beneficiary id simply is not found. */
    Optional<Beneficiary> findByIdAndCustomerId(Long id, Long customerId);

    Optional<Beneficiary> findByCustomerIdAndAccountNumber(Long customerId, String accountNumber);
}
