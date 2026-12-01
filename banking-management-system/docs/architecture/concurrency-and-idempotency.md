# Concurrency, Idempotency and Double-Entry Bookkeeping

## Race conditions and lost updates

Two withdrawals of 30 on a balance of 100, without locking:

| Step | Request A | Request B |
|---|---|---|
| 1 | reads balance 100 | reads balance 100 |
| 2 | writes 70 | writes 70 |

Both succeeded, yet 60 left the account and only 30 was deducted. That is a **lost update**. With four parallel
withdrawals of 30 the balance could even be driven negative.

## How this project prevents it

1. **Pessimistic lock (primary).** `AccountRepository.findByIdForUpdate` is annotated `@Lock(PESSIMISTIC_WRITE)`
   and runs `SELECT ... FOR UPDATE`. InnoDB locks that row until commit; request B waits, then reads the committed
   balance (70) and decides correctly. Locking reads always see the latest committed row.
2. **Optimistic lock (safety net).** `@Version` on `Account` and `Customer`. If a code path forgot the lock, the
   `UPDATE ... WHERE version = ?` affects 0 rows and Spring throws `ObjectOptimisticLockingFailureException`
   (mapped to HTTP 409, safe to retry). Customer profile edits rely on this alone because contention is low.
3. **CHECK constraint.** `balance >= 0` is the last line of defence even against a coding bug.
4. **Deadlock avoidance.** Transfers lock the account with the lower id first. Without this, A to B and B to A
   transfers could each hold one lock and wait forever.
5. **Never read an account before locking it.** Hibernate does not refresh an entity that is already in the
   persistence context when a later locked query returns it, so the destination is looked up by an id-only
   projection (`findIdByAccountNumber`) and loaded only through the locking query.
6. **READ_COMMITTED isolation** for money operations. It avoids InnoDB gap locks (fewer deadlocks); correctness
   comes from row locks, not from the isolation level.

## Idempotency

A client may time out and retry a payment. The `Idempotency-Key` header makes retries safe.

* Unique index `UNIQUE(requested_by_user_id, idempotency_key)` on `transactions`.
* The processor INSERTs the transaction row (flush) before changing balances, which claims the key.
* **Sequential retry:** the key is found and the stored `request_hash` (SHA-256 of type, account, amount,
  destination) is compared. Same request returns the original result; a different request returns 409.
* **Concurrent duplicates:** both pass the first lookup. One commits; the other fails on the unique index, its whole
  transaction rolls back, and `TransactionServiceImpl` (deliberately outside the transaction) catches the
  `DataIntegrityViolationException`, re-reads the winner's committed row and returns it.
* A failed operation rolls back completely, so retrying it with the same key simply runs it again.

## Double-entry bookkeeping

Sender 50,000, receiver 20,000, transfer 10,000:

| Account | Entry | Amount | balance_after |
|---|---|---|---|
| Sender | DEBIT | 10,000.00 | 40,000.00 |
| Receiver | CREDIT | 10,000.00 | 30,000.00 |

Total debits = total credits = 10,000.

Preventing incomplete or unbalanced ledgers:

* `LedgerService.recordEntry` uses `Propagation.MANDATORY`: calling it outside the money-moving transaction throws,
  so a stray ledger line cannot be written.
* Entries, balances and the transaction row share ONE database transaction: all commit or all roll back.
* `assertBalanced` sums DEBIT and CREDIT inside the same transaction and throws `LedgerImbalanceException`
  (rollback) if they differ.
* `transaction_entries` is append-only in the application; `amount > 0` and `balance_after >= 0` CHECKs apply.
* Audit query: per account, `balance = SUM(credits) - SUM(debits)` (see `sample-data.sql`).

Deposits and withdrawals are single-sided cash movements and carry one CREDIT or DEBIT line. A full general ledger
would add a cash/settlement account as the counter-entry; that is a documented extension.
