package com.banking.account.repository;

import com.banking.account.entity.Account;
import jakarta.persistence.LockModeType;
import com.banking.common.enums.AccountStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long>, JpaSpecificationExecutor<Account> {

    long countByStatus(AccountStatus status);

    /** Null when there are no accounts. */
    @Query("select sum(a.balance) from Account a")
    BigDecimal sumAllBalances();

    boolean existsByAccountNumber(String accountNumber);

    List<Account> findByCustomerIdOrderByIdAsc(Long customerId);

    /** Id-only lookup: deliberately does NOT load the entity, so a later locked read cannot be stale. */
    @Query("select a.id from Account a where a.accountNumber = :accountNumber")
    Optional<Long> findIdByAccountNumber(@Param("accountNumber") String accountNumber);

    /**
     * SELECT ... FOR UPDATE. Takes an InnoDB row lock held until the surrounding transaction ends, so
     * concurrent withdrawals/transfers on the same account run one after another and always see the
     * latest committed balance.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.id = :id")
    Optional<Account> findByIdForUpdate(@Param("id") Long id);
}
