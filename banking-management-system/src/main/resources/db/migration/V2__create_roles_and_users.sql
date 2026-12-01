CREATE TABLE roles (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    name       VARCHAR(30) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_roles_name UNIQUE (name),
    CONSTRAINT chk_roles_name CHECK (name IN ('ADMIN', 'CUSTOMER', 'BANK_MANAGER'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- customer_id is NULL for staff users (ADMIN / BANK_MANAGER); UNIQUE makes it one-to-one with customers
CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    customer_id   BIGINT       NULL,
    role_id       BIGINT       NOT NULL,
    email         VARCHAR(150) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email       UNIQUE (email),
    CONSTRAINT uk_users_customer_id UNIQUE (customer_id),
    CONSTRAINT fk_users_customer FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT fk_users_role     FOREIGN KEY (role_id)     REFERENCES roles (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_users_role_id ON users (role_id);

INSERT INTO roles (name) VALUES ('ADMIN'), ('CUSTOMER'), ('BANK_MANAGER');
