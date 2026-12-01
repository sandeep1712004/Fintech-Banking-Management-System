package com.banking.integration;

import com.banking.account.dto.AccountResponse;
import com.banking.account.dto.CreateAccountRequest;
import com.banking.account.service.AccountService;
import com.banking.common.enums.AccountType;
import com.banking.common.enums.TransactionType;
import com.banking.common.response.PageResponse;
import com.banking.customer.dto.request.RegisterCustomerRequest;
import com.banking.customer.repository.UserRepository;
import com.banking.customer.service.CustomerService;
import com.banking.ledger.dto.LedgerAuditResponse;
import com.banking.ledger.service.LedgerAuditService;
import com.banking.security.CustomUserDetails;
import com.banking.staff.dto.DashboardResponse;
import com.banking.staff.dto.StaffTransactionDetailResponse;
import com.banking.staff.service.StaffService;
import com.banking.transaction.dto.DepositRequest;
import com.banking.transaction.dto.TransactionResponse;
import com.banking.transaction.dto.TransferRequest;
import com.banking.transaction.service.TransactionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;

/** Staff search/lookup and the ledger audit against real MySQL. */
class StaffAdminIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired
    private CustomerService customerService;
    @Autowired
    private AccountService accountService;
    @Autowired
    private TransactionService transactionService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private StaffService staffService;
    @Autowired
    private LedgerAuditService ledgerAuditService;

    private record Fixture(CustomUserDetails caller, AccountResponse account) {
    }

    private Fixture newCustomerWithAccount(String openingDeposit) {
        String email = "staff-it-" + UUID.randomUUID() + "@test.com";
        String mobile = "9" + String.format("%09d", ThreadLocalRandom.current().nextLong(1_000_000_000L));
        customerService.register(new RegisterCustomerRequest("Staff", "Fixture", email, mobile,
                LocalDate.of(1995, 1, 1), "Chennai", "Password@123"));
        CustomUserDetails caller = CustomUserDetails.from(
                userRepository.findByEmailWithRoleAndCustomer(email).orElseThrow());
        AccountResponse account = accountService.createAccount(caller, new CreateAccountRequest(null, AccountType.SAVINGS));
        transactionService.deposit(caller, UUID.randomUUID().toString(),
                new DepositRequest(account.id(), new BigDecimal(openingDeposit), "seed"));
        return new Fixture(caller, account);
    }

    @Test
    void staffCanFindTransferByAccountNumberAndSeeLedgerEntries() {
        Fixture sender = newCustomerWithAccount("1000.00");
        Fixture receiver = newCustomerWithAccount("500.00");
        TransactionResponse transfer = transactionService.transfer(sender.caller(), UUID.randomUUID().toString(),
                new TransferRequest(sender.account().id(), receiver.account().accountNumber(),
                        new BigDecimal("250.00"), "audit"));

        PageResponse<TransactionResponse> page = staffService.searchTransactions(TransactionType.TRANSFER, null,
                sender.account().accountNumber(), null, null, null, null, 0, 10);
        StaffTransactionDetailResponse detail = staffService.getTransactionByReference(transfer.reference());

        assertThat(page.content()).extracting(TransactionResponse::reference).contains(transfer.reference());
        assertThat(detail.ledgerEntries()).hasSize(2);
    }

    @Test
    void staffCanSearchCustomersAndAccounts() {
        Fixture fixture = newCustomerWithAccount("100.00");

        assertThat(staffService.searchAccounts(null, null, fixture.caller().getCustomerId(), 0, 10).content())
                .hasSize(1);
        assertThat(staffService.searchCustomers("staff-it-", null, 0, 100).totalElements()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void dashboardCountsExistingData() {
        newCustomerWithAccount("100.00");

        DashboardResponse dashboard = staffService.dashboard();

        assertThat(dashboard.totalCustomers()).isGreaterThanOrEqualTo(1);
        assertThat(dashboard.depositsToday()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void ledgerAuditIsHealthyAfterNormalActivity() {
        Fixture sender = newCustomerWithAccount("1000.00");
        Fixture receiver = newCustomerWithAccount("500.00");
        transactionService.transfer(sender.caller(), UUID.randomUUID().toString(),
                new TransferRequest(sender.account().id(), receiver.account().accountNumber(),
                        new BigDecimal("100.00"), null));

        LedgerAuditResponse audit = ledgerAuditService.audit();

        assertThat(audit.balanceMismatches()).isEmpty();
        assertThat(audit.unbalancedTransfers()).isEmpty();
        assertThat(audit.completedWithoutEntries()).isEmpty();
        assertThat(audit.healthy()).isTrue();
    }
}
