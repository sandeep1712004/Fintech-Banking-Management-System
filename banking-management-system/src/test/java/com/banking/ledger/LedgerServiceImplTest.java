package com.banking.ledger;

import com.banking.common.enums.EntryType;
import com.banking.common.exception.LedgerImbalanceException;
import com.banking.ledger.repository.TransactionEntryRepository;
import com.banking.ledger.service.LedgerServiceImpl;
import com.banking.transaction.entity.BankTransaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LedgerServiceImplTest {

    @Mock
    private TransactionEntryRepository entryRepository;

    private LedgerServiceImpl ledgerService;
    private BankTransaction tx;

    @BeforeEach
    void setUp() {
        ledgerService = new LedgerServiceImpl(entryRepository);
        tx = new BankTransaction();
        ReflectionTestUtils.setField(tx, "id", 1L);
        tx.setReference("TXN-TEST");
    }

    @Test
    void balancedLedgerPasses() {
        when(entryRepository.sumAmount(1L, EntryType.DEBIT)).thenReturn(new BigDecimal("10000.00"));
        when(entryRepository.sumAmount(1L, EntryType.CREDIT)).thenReturn(new BigDecimal("10000.00"));

        assertThatCode(() -> ledgerService.assertBalanced(tx)).doesNotThrowAnyException();
    }

    @Test
    void unbalancedLedgerIsRejected() {
        when(entryRepository.sumAmount(1L, EntryType.DEBIT)).thenReturn(new BigDecimal("10000.00"));
        when(entryRepository.sumAmount(1L, EntryType.CREDIT)).thenReturn(new BigDecimal("9999.99"));

        assertThatThrownBy(() -> ledgerService.assertBalanced(tx)).isInstanceOf(LedgerImbalanceException.class);
    }

    @Test
    void missingCreditSideIsRejected() {
        when(entryRepository.sumAmount(1L, EntryType.DEBIT)).thenReturn(new BigDecimal("10.00"));
        when(entryRepository.sumAmount(1L, EntryType.CREDIT)).thenReturn(null);

        assertThatThrownBy(() -> ledgerService.assertBalanced(tx)).isInstanceOf(LedgerImbalanceException.class);
    }
}
