-- Double-entry ledger lines. Rows are append-only: the application never updates or deletes them.
CREATE TABLE transaction_entries (
    id             BIGINT         NOT NULL AUTO_INCREMENT,
    transaction_id BIGINT         NOT NULL,
    account_id     BIGINT         NOT NULL,
    entry_type     VARCHAR(10)    NOT NULL,
    amount         DECIMAL(19, 2) NOT NULL,
    balance_after  DECIMAL(19, 2) NOT NULL,
    created_at     DATETIME(6)    NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at     DATETIME(6)    NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_entries_transaction FOREIGN KEY (transaction_id) REFERENCES transactions (id),
    CONSTRAINT fk_entries_account     FOREIGN KEY (account_id)     REFERENCES accounts (id),
    CONSTRAINT chk_entries_amount_positive CHECK (amount > 0),
    CONSTRAINT chk_entries_balance_after   CHECK (balance_after >= 0),
    CONSTRAINT chk_entries_type CHECK (entry_type IN ('DEBIT', 'CREDIT'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_entries_transaction ON transaction_entries (transaction_id);
CREATE INDEX idx_entries_account_created ON transaction_entries (account_id, created_at);
