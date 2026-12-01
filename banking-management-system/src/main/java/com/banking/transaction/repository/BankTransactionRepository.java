package com.banking.transaction.repository;

import com.banking.common.enums.TransactionStatus;
import com.banking.common.enums.TransactionType;
import com.banking.transaction.entity.BankTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

public interface BankTransactionRepository extends JpaRepository<BankTransaction, Long>, JpaSpecificationExecutor<BankTransaction> {

    /** Staff search: redeclared so both accounts are fetched in the same query (no N+1). */
    @Override
    @EntityGraph(attributePaths = {"sourceAccount", "destinationAccount"})
    Page<BankTransaction> findAll(Specification<BankTransaction> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"sourceAccount", "destinationAccount"})
    Optional<BankTransaction> findByReference(String reference);

    long countByTypeAndStatusAndCreatedAtGreaterThanEqual(TransactionType type, TransactionStatus status, LocalDateTime from);

    /** Null when nothing matches. */
    @Query("select sum(t.amount) from BankTransaction t where t.status = :status and t.createdAt >= :from")
    BigDecimal sumAmountSince(@Param("status") TransactionStatus status, @Param("from") LocalDateTime from);

    /** Entity graph loads both accounts in the same query so the mapper never triggers lazy loads (N+1). */
    @EntityGraph(attributePaths = {"sourceAccount", "destinationAccount"})
    Optional<BankTransaction> findByRequestedByUserIdAndIdempotencyKey(Long requestedByUserId, String idempotencyKey);

    @Query(value = "select t from BankTransaction t "
            + "left join fetch t.sourceAccount left join fetch t.destinationAccount "
            + "where (t.sourceAccount.id = :accountId or t.destinationAccount.id = :accountId) "
            + "and t.createdAt >= :from and t.createdAt < :to",
            countQuery = "select count(t) from BankTransaction t "
                    + "where (t.sourceAccount.id = :accountId or t.destinationAccount.id = :accountId) "
                    + "and t.createdAt >= :from and t.createdAt < :to")
    Page<BankTransaction> findHistory(@Param("accountId") Long accountId,
                                      @Param("from") LocalDateTime from,
                                      @Param("to") LocalDateTime to,
                                      Pageable pageable);

    @Query(value = "select t from BankTransaction t "
            + "left join fetch t.sourceAccount left join fetch t.destinationAccount "
            + "where (t.sourceAccount.id = :accountId or t.destinationAccount.id = :accountId) "
            + "and t.type = :type and t.createdAt >= :from and t.createdAt < :to",
            countQuery = "select count(t) from BankTransaction t "
                    + "where (t.sourceAccount.id = :accountId or t.destinationAccount.id = :accountId) "
                    + "and t.type = :type and t.createdAt >= :from and t.createdAt < :to")
    Page<BankTransaction> findHistoryByType(@Param("accountId") Long accountId,
                                            @Param("type") TransactionType type,
                                            @Param("from") LocalDateTime from,
                                            @Param("to") LocalDateTime to,
                                            Pageable pageable);
}
