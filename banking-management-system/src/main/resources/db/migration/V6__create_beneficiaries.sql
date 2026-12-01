CREATE TABLE beneficiaries (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    customer_id      BIGINT       NOT NULL,
    beneficiary_name VARCHAR(120) NOT NULL,
    account_number   VARCHAR(20)  NOT NULL,
    bank_name        VARCHAR(100) NOT NULL,
    ifsc_code        VARCHAR(11)  NOT NULL,
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_beneficiaries_customer_account UNIQUE (customer_id, account_number),
    CONSTRAINT fk_beneficiaries_customer FOREIGN KEY (customer_id) REFERENCES customers (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_beneficiaries_customer_active ON beneficiaries (customer_id, active);
