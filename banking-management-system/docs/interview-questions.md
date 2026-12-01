# Interview Questions and Answers

1. **Why a modular monolith?** One deployable and one database transaction cover debit, credit and ledger atomically.
   Microservices would need sagas or distributed transactions. Package boundaries keep a later split possible.
2. **Why BigDecimal and DECIMAL(19,2)?** double/float cannot represent 0.1 exactly, so errors accumulate. BigDecimal
   and DECIMAL are exact.
3. **What is a lost update and how do you prevent it?** Two transactions read the same balance and overwrite each
   other. Prevent it with `SELECT ... FOR UPDATE` (pessimistic) and/or `@Version` (optimistic).
4. **Pessimistic vs optimistic locking?** Pessimistic blocks others and suits high contention on hot rows (accounts).
   Optimistic detects conflicts at commit and suits low contention (profiles); the loser retries.
5. **How are deadlocks avoided in transfers?** A global lock order: always lock the lower account id first.
6. **Why READ_COMMITTED?** It avoids InnoDB gap locks, so fewer lock waits and deadlocks. Row locks give correctness.
7. **What is idempotency and how is it implemented here?** Repeating a request has the same effect as sending it once.
   A client-supplied key, a unique index on (user, key), and a request hash to detect misuse.
8. **How do concurrent duplicate requests behave?** One wins the unique index; the other rolls back and, from outside the
   transaction, returns the winner's stored result.
9. **Why is TransactionServiceImpl not @Transactional?** The retry lookup must run after the failed transaction has
   rolled back, in a fresh transaction.
10. **What is double-entry bookkeeping?** Each movement is recorded as equal debit and credit lines, so the books can
    be audited: total debits equal total credits.
11. **Why `Propagation.MANDATORY` on the ledger?** It forbids writing ledger lines outside the money-moving transaction.
12. **Why `ddl-auto=validate` with Flyway?** Migrations are versioned and reviewable; Hibernate only verifies the
    mapping matches. `update` can silently alter production schemas.
13. **What is the N+1 problem?** One query for a list plus one query per row for a lazy association. Fixed with
    `join fetch`, `@EntityGraph`, or projections.
14. **Why `open-in-view=false`?** It stops lazy loading from the web layer, which hides N+1 and keeps connections short.
15. **How is JWT validated on each request?** Signature and expiry are verified, then the user is reloaded so disabled
    users lose access immediately. The filter only authenticates; authorization is `@PreAuthorize` plus ownership checks.
16. **Why BCrypt?** It is slow and salted by design, which resists brute force and rainbow tables.
17. **401 vs 403?** 401 means not authenticated; 403 means authenticated but not allowed.
18. **Why return 409 for deadlocks and optimistic failures?** The request conflicted with concurrent work and can be
    retried safely.
19. **Why not delete financial records?** Auditability and regulation; use status flags and compensating entries.
20. **Why don't tests use H2?** H2 does not reproduce InnoDB locking, CHECK enforcement and unique-index timing, which are
    exactly what these tests verify.
