# Database Performance Notes

## Indexes

| Index | Serves |
|---|---|
| `uk_customers_email`, `uk_customers_mobile`, `uk_accounts_account_number`, `uk_transactions_reference` | uniqueness and point lookups |
| `uk_transactions_user_idempotency` | idempotency check and race arbitration |
| `idx_accounts_customer_id` | "my accounts" |
| `idx_transactions_source_created`, `idx_transactions_dest_created` | history: account + date range, sorted by created_at |
| `idx_entries_transaction`, `idx_entries_account_created` | ledger sums and statements |
| `idx_beneficiaries_customer_active` | beneficiary list |

## EXPLAIN

Run in MySQL Workbench (replace the id):

```sql
EXPLAIN SELECT * FROM transactions
WHERE (source_account_id = 1 OR destination_account_id = 1)
  AND created_at >= '2026-01-01' AND created_at < '2027-01-01'
ORDER BY created_at DESC LIMIT 20;
```

Check `type` and `key`: you want `index_merge` or `range`, not `ALL` (full scan). `rows` should be small.
Also run `EXPLAIN SELECT * FROM accounts WHERE id = 1 FOR UPDATE;` (`type = const`, locks exactly one row).

## Pagination and sorting

History uses `Pageable` with a whitelisted sort field (`createdAt`, `amount`, `type`, `status`) plus `id` as a stable
tie-breaker; page size is capped at 100. For very deep pages, switch to keyset pagination
(`WHERE created_at < :lastSeen`) because `OFFSET n` still scans n rows.

## Lazy vs eager loading and N+1

* All `@ManyToOne` / `@OneToOne` are `LAZY`.
* `spring.jpa.open-in-view=false`, so a lazy association touched in a controller fails fast instead of silently
  issuing queries.
* History uses `left join fetch` on both accounts: 2 queries (page + count) instead of 1 + 2N.
* The idempotency lookup and login use `@EntityGraph` / `join fetch` for the same reason.
* `Account.customerId` is a read-only mirror of the FK so ownership checks never load `Customer`.
