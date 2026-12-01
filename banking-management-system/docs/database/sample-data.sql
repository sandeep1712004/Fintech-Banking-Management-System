-- OPTIONAL demo data for local development ONLY (never load into a real environment).
-- Run AFTER the application has started once (Flyway must have created the tables and roles).
-- Both demo customers log in with the password:  Password@123
USE banking_db;

INSERT INTO customers (first_name, last_name, email, mobile, date_of_birth, address, status)
VALUES ('Asha', 'Kumar', 'asha@demo.com', '9876500001', '1995-05-20', 'Chennai',   'ACTIVE'),
       ('Ravi', 'Iyer',  'ravi@demo.com', '9876500002', '1993-11-02', 'Bengaluru', 'ACTIVE');

INSERT INTO users (customer_id, role_id, email, password_hash, enabled)
SELECT c.id, (SELECT id FROM roles WHERE name = 'CUSTOMER'), c.email, '$2a$10$j/HALWhYxOO4QwCpeOWV5O6f1hSOAUq5FDqC1eEHyXxugJe5A1fn2', TRUE
FROM customers c WHERE c.email IN ('asha@demo.com', 'ravi@demo.com');

INSERT INTO accounts (account_number, customer_id, account_type, balance, status)
SELECT '100000000001', id, 'SAVINGS', 50000.00, 'ACTIVE' FROM customers WHERE email = 'asha@demo.com';
INSERT INTO accounts (account_number, customer_id, account_type, balance, status)
SELECT '100000000002', id, 'SAVINGS', 20000.00, 'ACTIVE' FROM customers WHERE email = 'ravi@demo.com';

-- Opening deposits so balances are backed by ledger entries
INSERT INTO transactions (reference, idempotency_key, request_hash, requested_by_user_id, transaction_type, status,
                          amount, source_account_id, destination_account_id, description)
SELECT 'TXNSEED00000001', 'seed-asha-open', 'seed', u.id, 'DEPOSIT', 'COMPLETED', 50000.00, NULL, a.id, 'Opening deposit'
FROM users u JOIN accounts a ON a.account_number = '100000000001' WHERE u.email = 'asha@demo.com';
INSERT INTO transactions (reference, idempotency_key, request_hash, requested_by_user_id, transaction_type, status,
                          amount, source_account_id, destination_account_id, description)
SELECT 'TXNSEED00000002', 'seed-ravi-open', 'seed', u.id, 'DEPOSIT', 'COMPLETED', 20000.00, NULL, a.id, 'Opening deposit'
FROM users u JOIN accounts a ON a.account_number = '100000000002' WHERE u.email = 'ravi@demo.com';

INSERT INTO transaction_entries (transaction_id, account_id, entry_type, amount, balance_after)
SELECT t.id, t.destination_account_id, 'CREDIT', t.amount, t.amount
FROM transactions t WHERE t.reference IN ('TXNSEED00000001', 'TXNSEED00000002');

-- Handy checks
-- SELECT account_number, balance FROM accounts;
-- SELECT transaction_id, SUM(CASE entry_type WHEN 'DEBIT' THEN amount ELSE 0 END) AS debits,
--        SUM(CASE entry_type WHEN 'CREDIT' THEN amount ELSE 0 END) AS credits
--   FROM transaction_entries GROUP BY transaction_id;
