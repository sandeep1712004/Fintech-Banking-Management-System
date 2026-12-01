package com.banking.beneficiary;

import com.banking.account.repository.AccountRepository;
import com.banking.beneficiary.dto.BeneficiaryRequest;
import com.banking.beneficiary.dto.BeneficiaryResponse;
import com.banking.beneficiary.entity.Beneficiary;
import com.banking.beneficiary.repository.BeneficiaryRepository;
import com.banking.beneficiary.service.BeneficiaryServiceImpl;
import com.banking.common.enums.AccountStatus;
import com.banking.common.exception.AccountInactiveException;
import com.banking.common.exception.BadRequestException;
import com.banking.common.exception.DuplicateResourceException;
import com.banking.common.exception.ResourceNotFoundException;
import com.banking.common.exception.UnauthorizedAccessException;
import com.banking.customer.entity.Customer;
import com.banking.customer.repository.CustomerRepository;
import com.banking.testsupport.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BeneficiaryServiceImplTest {

    @Mock
    private BeneficiaryRepository beneficiaryRepository;
    @Mock
    private AccountRepository accountRepository;
    @Mock
    private CustomerRepository customerRepository;

    private BeneficiaryServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new BeneficiaryServiceImpl(beneficiaryRepository, accountRepository, customerRepository);
    }

    private BeneficiaryRequest request(String accountNumber) {
        return new BeneficiaryRequest("Ravi Kumar", accountNumber, "Other Bank", "ABCD0123456");
    }

    @Test
    void addsExternalBeneficiary() {
        when(accountRepository.findIdByAccountNumber("123456789012")).thenReturn(Optional.empty());
        when(beneficiaryRepository.findByCustomerIdAndAccountNumber(10L, "123456789012")).thenReturn(Optional.empty());
        when(customerRepository.getReferenceById(10L)).thenReturn(new Customer());

        BeneficiaryResponse response = service.add(TestData.customerCaller(1L, 10L), request("123456789012"));

        assertThat(response.name()).isEqualTo("Ravi Kumar");
        assertThat(response.active()).isTrue();
    }

    @Test
    void rejectsDuplicateActiveBeneficiary() {
        Beneficiary existing = new Beneficiary();
        existing.setActive(true);
        when(accountRepository.findIdByAccountNumber("123456789012")).thenReturn(Optional.empty());
        when(beneficiaryRepository.findByCustomerIdAndAccountNumber(10L, "123456789012")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.add(TestData.customerCaller(1L, 10L), request("123456789012")))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void rejectsOwnAccountAsBeneficiary() {
        when(accountRepository.findIdByAccountNumber("100000000001")).thenReturn(Optional.of(1L));
        when(accountRepository.findById(1L)).thenReturn(Optional.of(
                TestData.account(1L, 10L, "100000000001", "0.00", AccountStatus.ACTIVE)));

        assertThatThrownBy(() -> service.add(TestData.customerCaller(1L, 10L), request("100000000001")))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void rejectsInactiveInternalAccount() {
        when(accountRepository.findIdByAccountNumber("100000000002")).thenReturn(Optional.of(2L));
        when(accountRepository.findById(2L)).thenReturn(Optional.of(
                TestData.account(2L, 20L, "100000000002", "0.00", AccountStatus.INACTIVE)));

        assertThatThrownBy(() -> service.add(TestData.customerCaller(1L, 10L), request("100000000002")))
                .isInstanceOf(AccountInactiveException.class);
    }

    @Test
    void staffUsersCannotManageBeneficiaries() {
        assertThatThrownBy(() -> service.list(TestData.staffCaller()))
                .isInstanceOf(UnauthorizedAccessException.class);
    }

    @Test
    void anotherCustomersBeneficiaryIsNotFound() {
        when(beneficiaryRepository.findByIdAndCustomerId(7L, 10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(TestData.customerCaller(1L, 10L), 7L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deactivateIsASoftDelete() {
        Beneficiary existing = new Beneficiary();
        existing.setActive(true);
        when(beneficiaryRepository.findByIdAndCustomerId(7L, 10L)).thenReturn(Optional.of(existing));

        service.deactivate(TestData.customerCaller(1L, 10L), 7L);

        assertThat(existing.isActive()).isFalse();
    }
}
