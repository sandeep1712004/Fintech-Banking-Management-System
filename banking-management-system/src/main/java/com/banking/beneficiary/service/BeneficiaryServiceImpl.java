package com.banking.beneficiary.service;

import com.banking.account.entity.Account;
import com.banking.account.repository.AccountRepository;
import com.banking.beneficiary.dto.BeneficiaryRequest;
import com.banking.beneficiary.dto.BeneficiaryResponse;
import com.banking.beneficiary.dto.UpdateBeneficiaryRequest;
import com.banking.beneficiary.entity.Beneficiary;
import com.banking.beneficiary.mapper.BeneficiaryMapper;
import com.banking.beneficiary.repository.BeneficiaryRepository;
import com.banking.common.exception.AccountInactiveException;
import com.banking.common.exception.BadRequestException;
import com.banking.common.exception.DuplicateResourceException;
import com.banking.common.exception.ResourceNotFoundException;
import com.banking.common.exception.UnauthorizedAccessException;
import com.banking.customer.repository.CustomerRepository;
import com.banking.security.CustomUserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class BeneficiaryServiceImpl implements BeneficiaryService {

    private final BeneficiaryRepository beneficiaryRepository;
    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;

    public BeneficiaryServiceImpl(BeneficiaryRepository beneficiaryRepository, AccountRepository accountRepository,
                                  CustomerRepository customerRepository) {
        this.beneficiaryRepository = beneficiaryRepository;
        this.accountRepository = accountRepository;
        this.customerRepository = customerRepository;
    }

    @Override
    @Transactional
    public BeneficiaryResponse add(CustomUserDetails caller, BeneficiaryRequest request) {
        Long customerId = requireCustomerId(caller);
        validateAccountInformation(customerId, request.accountNumber());

        Optional<Beneficiary> existing =
                beneficiaryRepository.findByCustomerIdAndAccountNumber(customerId, request.accountNumber());
        if (existing.isPresent()) {
            Beneficiary b = existing.get();
            if (b.isActive()) {
                throw new DuplicateResourceException("Beneficiary with this account number already exists");
            }
            // Re-adding a previously deactivated beneficiary reactivates it with the new details.
            b.setName(request.name().trim());
            b.setBankName(request.bankName().trim());
            b.setIfscCode(request.ifscCode());
            b.setActive(true);
            return BeneficiaryMapper.toResponse(b);
        }

        Beneficiary beneficiary = new Beneficiary();
        beneficiary.setCustomer(customerRepository.getReferenceById(customerId));
        beneficiary.setName(request.name().trim());
        beneficiary.setAccountNumber(request.accountNumber());
        beneficiary.setBankName(request.bankName().trim());
        beneficiary.setIfscCode(request.ifscCode());
        beneficiary.setActive(true);
        beneficiaryRepository.save(beneficiary);
        return BeneficiaryMapper.toResponse(beneficiary);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BeneficiaryResponse> list(CustomUserDetails caller) {
        Long customerId = requireCustomerId(caller);
        return beneficiaryRepository.findByCustomerIdAndActiveTrueOrderByIdDesc(customerId).stream()
                .map(BeneficiaryMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BeneficiaryResponse get(CustomUserDetails caller, Long id) {
        return BeneficiaryMapper.toResponse(findOwned(caller, id));
    }

    @Override
    @Transactional
    public BeneficiaryResponse update(CustomUserDetails caller, Long id, UpdateBeneficiaryRequest request) {
        Beneficiary beneficiary = findOwned(caller, id);
        beneficiary.setName(request.name().trim());
        beneficiary.setBankName(request.bankName().trim());
        beneficiary.setIfscCode(request.ifscCode());
        return BeneficiaryMapper.toResponse(beneficiary);
    }

    /** Soft delete: the row is kept for audit, only the active flag is cleared. */
    @Override
    @Transactional
    public void deactivate(CustomUserDetails caller, Long id) {
        findOwned(caller, id).setActive(false);
    }

    /**
     * Beneficiary account validation: if the account belongs to this bank it must be active and must not be the
     * caller's own account. Accounts at other banks cannot be verified here and are accepted by format.
     */
    private void validateAccountInformation(Long customerId, String accountNumber) {
        Optional<Long> internalId = accountRepository.findIdByAccountNumber(accountNumber);
        if (internalId.isEmpty()) {
            return;
        }
        Account account = accountRepository.findById(internalId.get())
                .orElseThrow(() -> new ResourceNotFoundException("Account", accountNumber));
        if (customerId.equals(account.getCustomerId())) {
            throw new BadRequestException("You cannot add your own account as a beneficiary");
        }
        if (!account.isActive()) {
            throw new AccountInactiveException(accountNumber);
        }
    }

    private Beneficiary findOwned(CustomUserDetails caller, Long id) {
        Long customerId = requireCustomerId(caller);
        return beneficiaryRepository.findByIdAndCustomerId(id, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Beneficiary", id));
    }

    private Long requireCustomerId(CustomUserDetails caller) {
        if (caller.getCustomerId() == null) {
            throw new UnauthorizedAccessException("Beneficiaries are available to customers only");
        }
        return caller.getCustomerId();
    }
}
