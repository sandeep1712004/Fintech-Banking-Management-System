package com.banking.ledger.repository;

import com.banking.common.enums.EntryType;
import com.banking.ledger.entity.TransactionEntry;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface TransactionEntryRepository extends JpaRepository<TransactionEntry, Long> {

    /** Returns null when there are no rows of that type. */
    @Query("select sum(e.amount) from TransactionEntry e where e.transaction.id = :transactionId and e.entryType = :type")
    BigDecimal sumAmount(@Param("transactionId") Long transactionId, @Param("type") EntryType type);

    @EntityGraph(attributePaths = {"account", "transaction"})
    List<TransactionEntry> findByTransactionIdOrderByIdAsc(Long transactionId);
}
