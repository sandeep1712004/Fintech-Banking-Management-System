package com.banking.ledger.service;

import com.banking.ledger.dto.LedgerAuditResponse;
import com.banking.ledger.dto.LedgerAuditResponse.BalanceMismatch;
import com.banking.ledger.dto.LedgerAuditResponse.UnbalancedTransfer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Read-only integrity checks run as plain SQL aggregates (faster and simpler than loading entities).
 * Three invariants: (1) every account balance equals credits minus debits, (2) every transfer has equal debit and
 * credit totals, (3) every COMPLETED transaction has at least one ledger line.
 */
@Service
public class LedgerAuditServiceImpl implements LedgerAuditService {

    private static final String BALANCE_SQL = """
            SELECT a.id, a.account_number, a.balance,
                   COALESCE(SUM(CASE WHEN e.entry_type = 'CREDIT' THEN e.amount ELSE -e.amount END), 0) AS ledger_balance
            FROM accounts a
            LEFT JOIN transaction_entries e ON e.account_id = a.id
            GROUP BY a.id, a.account_number, a.balance
            HAVING a.balance <> COALESCE(SUM(CASE WHEN e.entry_type = 'CREDIT' THEN e.amount ELSE -e.amount END), 0)
            LIMIT 100
            """;

    private static final String TRANSFER_SQL = """
            SELECT t.id, t.reference,
                   SUM(CASE WHEN e.entry_type = 'DEBIT' THEN e.amount ELSE 0 END) AS debits,
                   SUM(CASE WHEN e.entry_type = 'CREDIT' THEN e.amount ELSE 0 END) AS credits
            FROM transactions t
            JOIN transaction_entries e ON e.transaction_id = t.id
            WHERE t.transaction_type = 'TRANSFER'
            GROUP BY t.id, t.reference
            HAVING debits <> credits
            LIMIT 100
            """;

    private static final String MISSING_SQL = """
            SELECT t.reference
            FROM transactions t
            LEFT JOIN transaction_entries e ON e.transaction_id = t.id
            WHERE t.status = 'COMPLETED' AND e.id IS NULL
            LIMIT 100
            """;

    private final JdbcTemplate jdbcTemplate;

    public LedgerAuditServiceImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional(readOnly = true)
    public LedgerAuditResponse audit() {
        List<BalanceMismatch> mismatches = jdbcTemplate.query(BALANCE_SQL, (rs, i) -> new BalanceMismatch(
                rs.getLong("id"), rs.getString("account_number"),
                rs.getBigDecimal("balance"), rs.getBigDecimal("ledger_balance")));
        List<UnbalancedTransfer> unbalanced = jdbcTemplate.query(TRANSFER_SQL, (rs, i) -> new UnbalancedTransfer(
                rs.getLong("id"), rs.getString("reference"),
                rs.getBigDecimal("debits"), rs.getBigDecimal("credits")));
        List<String> missing = jdbcTemplate.query(MISSING_SQL, (rs, i) -> rs.getString("reference"));

        boolean healthy = mismatches.isEmpty() && unbalanced.isEmpty() && missing.isEmpty();
        return new LedgerAuditResponse(healthy, mismatches, unbalanced, missing, LocalDateTime.now());
    }
}
