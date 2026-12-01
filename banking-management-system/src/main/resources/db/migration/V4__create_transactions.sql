CREATE TABLE transactions (
    id                     BIGINT         NOT NULL AUTO_INCREMENT,
    reference              VARCHAR(40)    NOT NULL,
    idempotency_key        VARCHAR(64)    NOT NULL,
    request_hash           VARCHAR(64)    NOT NULL,
    requested_by_user_id   BIGINT         NOT NULL,
    transaction_type       VARCHAR(20)    NOT NULL,
    status                 VARCHAR(20)    NOT NULL,
    amount                 DECIMAL(19, 2) NOT NULL,
    source_account_id      BIGINT         NULL,
    destination_account_id BIGINT         NULL,
    description            VARCHAR(255)   NULL,
    created_at             DATETIME(6)    NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at             DATETIME(6)    NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_transactions_reference UNIQUE (reference),
    -- Idempotency: the same user cannot reuse a key. Concurrent duplicates lose on this index.
    CONSTRAINT uk_transactions_user_idempotency UNIQUE (requested_by_user_id, idempotency_key),
    CONSTRAINT fk_transactions_user   FOREIGN KEY (requested_by_user_id)   REFERENCES users (id),
    CONSTRAINT fk_transactions_source FOREIGN KEY (source_account_id)      REFERENCES accounts (id),
    CONSTRAINT fk_transactions_dest   FOREIGN KEY (destination_account_id) REFERENCES accounts (id),
    CONSTRAINT chk_transactions_amount_positive CHECK (amount > 0),
    CONSTRAINT chk_transactions_type   CHECK (transaction_type IN ('DEPOSIT', 'WITHDRAWAL', 'TRANSFER')),
    CONSTRAINT chk_transactions_status CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED')),
    CONSTRAINT chk_transactions_accounts CHECK (
        (transaction_type = 'DEPOSIT'    AND source_account_id IS NULL     AND destination_account_id IS NOT NULL) OR
        (transaction_type = 'WITHDRAWAL' AND source_account_id IS NOT NULL AND destination_account_id IS NULL) OR
        (transaction_type = 'TRANSFER'   AND source_account_id IS NOT NULL AND destination_account_id IS NOT NULL
                                         AND source_account_id <> destination_account_id)
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- History queries filter by account + date range and sort by created_at
CREATE INDEX idx_transactions_source_created ON transactions (source_account_id, created_at);
CREATE INDEX idx_transactions_dest_created   ON transactions (destination_account_id, created_at);
CREATE INDEX idx_transactions_type_created   ON transactions (transaction_type, created_at);
