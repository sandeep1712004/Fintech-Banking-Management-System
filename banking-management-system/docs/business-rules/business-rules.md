# Business Rules and Where They Are Enforced

| # | Rule | Enforcement |
|---|---|---|
| 1 | Deposit amount > 0 | `@DecimalMin("0.01")` on the DTO; `normalize()` in TransactionProcessor; DB `chk_transactions_amount_positive` |
| 2 | Withdrawal amount > 0 | same as rule 1 |
| 3 | Balance never negative | `Account.debit()` guard; DB `chk_accounts_balance_non_negative`; row lock |
| 4 | Inactive accounts cannot transact | `AccountAccessValidator.assertActive` (both sides of a transfer) |
| 5 | Sender and receiver differ | check in `transfer()`; DB `chk_transactions_accounts` |
| 6 | Sufficient balance | `Account.debit()` throws `InsufficientBalanceException` (422) |
| 7 | Debit and credit succeed together | single `@Transactional` in TransactionProcessor |
| 8 | Failed transfer rolls back everything | RuntimeException rolls back; test `failedTransferRollsBackEverything` |
| 9 | No duplicate transactions | Idempotency-Key, unique index, request hash |
| 10 | Unique account numbers | unique index plus retry in `generateUniqueAccountNumber` |
| 11 | Unique transaction references | `uk_transactions_reference` plus secure random reference |
| 12 | BigDecimal for money | `DECIMAL(19,2)` columns and `BigDecimal` everywhere |
| 13 | Balanced ledger for transfers | `LedgerService.assertBalanced` inside the transaction |
| 14 | No physical deletes of financial records | no delete path or endpoint; beneficiaries are soft-deleted |
| 15 | No cross-customer access | `AccountAccessValidator.assertCanAccess`; beneficiary queries include the customer id |
| 16 | Concurrent withdrawals are safe | `SELECT ... FOR UPDATE`; test `concurrentWithdrawalsNeverCreateNegativeBalance` |

Additional rules: customers must be 18 or older; email and mobile are unique; passwords must be strong and are stored
as BCrypt; only ACTIVE customers can open accounts; suspended or inactive customers cannot log in; only ADMIN and
BANK_MANAGER can activate or deactivate accounts or change customer status.
