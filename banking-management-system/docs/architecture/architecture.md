# Architecture and Diagrams

All diagrams are Mermaid: they render on GitHub and in IntelliJ's Markdown preview.

## 1. System architecture

```mermaid
flowchart TD
    C[Client: Postman / Swagger UI] -->|HTTP + JWT| F[Security filter chain<br/>JwtAuthenticationFilter]
    F --> CT[REST controllers<br/>HTTP, @Valid, DTOs]
    CT --> S[Service layer<br/>business rules, @Transactional]
    S --> R[Repositories<br/>Spring Data JPA, @Lock]
    R --> H[Hibernate / JPA]
    H --> DB[(MySQL 8 InnoDB<br/>schema owned by Flyway)]
    S -. throws .-> EX[GlobalExceptionHandler<br/>@RestControllerAdvice]
    EX --> C
```

| Component | Purpose |
|---|---|
| JwtAuthenticationFilter | Validates the Bearer token, reloads the user, fills the SecurityContext |
| Controllers | Translate HTTP to service calls; never contain business logic |
| Services | Business rules, ownership checks, transaction boundaries |
| TransactionProcessor | The only code that changes balances; one DB transaction per operation |
| LedgerService | Writes double-entry lines (Propagation.MANDATORY) and verifies they balance |
| Repositories | Queries and row locks (`SELECT ... FOR UPDATE`) |
| GlobalExceptionHandler | One consistent error envelope, no stack-trace leakage |

## 2. Package architecture

```mermaid
flowchart LR
    config --> security
    authentication --> security
    customer --> role
    account --> customer
    transaction --> account
    transaction --> ledger
    ledger --> account
    beneficiary --> account
    beneficiary --> customer
    customer --> common
    account --> common
    transaction --> common
    ledger --> common
    beneficiary --> common
```

Each feature package holds controller / service / repository / entity / dto / mapper. `common` holds enums,
exceptions, the response envelope, utilities and custom validators.

## 3. Database ER diagram

```mermaid
erDiagram
    customers ||--o| users : "login identity"
    roles ||--o{ users : "has role"
    customers ||--o{ accounts : owns
    customers ||--o{ beneficiaries : keeps
    accounts ||--o{ transactions : "source or destination"
    users ||--o{ transactions : "requested by"
    transactions ||--|{ transaction_entries : "ledger lines"
    accounts ||--o{ transaction_entries : "posted to"

    customers {
        bigint id PK
        varchar email UK
        varchar mobile UK
        varchar status
        bigint version
    }
    users {
        bigint id PK
        bigint customer_id FK
        bigint role_id FK
        varchar email UK
        varchar password_hash
    }
    roles {
        bigint id PK
        varchar name UK
    }
    accounts {
        bigint id PK
        varchar account_number UK
        bigint customer_id FK
        decimal balance
        bigint version
    }
    transactions {
        bigint id PK
        varchar reference UK
        varchar idempotency_key
        bigint requested_by_user_id FK
        varchar transaction_type
        decimal amount
    }
    transaction_entries {
        bigint id PK
        bigint transaction_id FK
        bigint account_id FK
        varchar entry_type
        decimal amount
        decimal balance_after
    }
    beneficiaries {
        bigint id PK
        bigint customer_id FK
        varchar account_number
        boolean active
    }
```

customers 1-to-0..1 users (UNIQUE customer_id); customers 1-to-many accounts; transactions 1-to-many
transaction_entries. `UNIQUE(requested_by_user_id, idempotency_key)` on transactions implements idempotency.

## 4. Authentication flow

```mermaid
flowchart TD
    A[POST /api/auth/login] --> B{Valid JSON?}
    B -- no --> E1[400 VALIDATION_FAILED]
    B -- yes --> C[AuthenticationManager: load user + BCrypt compare]
    C -- bad password or unknown user --> E2[401 BAD_CREDENTIALS]
    C -- disabled user or inactive customer --> E3[403 ACCOUNT_DISABLED]
    C -- ok --> D[JwtService signs HS256 token]
    D --> F[200 token + role + customerId]
    G[Later request with Bearer token] --> H{Signature and expiry ok?}
    H -- no --> I[401 UNAUTHENTICATED]
    H -- yes --> J[Reload user, check enabled]
    J --> K{Role and ownership allowed?}
    K -- no --> L[403 ACCESS_DENIED]
    K -- yes --> M[Controller runs]
```

## 5. Deposit workflow

```mermaid
flowchart TD
    A[POST /deposit + Idempotency-Key] --> B[Validate key and amount > 0]
    B --> C{Key already used?}
    C -- same request --> R[Return original result]
    C -- different request --> X[409 IDEMPOTENCY_KEY_REUSED]
    C -- new --> D[Lock account row FOR UPDATE]
    D --> E{Owner or staff? Account ACTIVE?}
    E -- no --> Y[403 or 422, rollback]
    E -- yes --> F[INSERT transaction PENDING, claims key]
    F --> G[balance += amount]
    G --> H[INSERT CREDIT ledger entry]
    H --> I[status COMPLETED, COMMIT]
```

## 6. Withdrawal workflow

```mermaid
flowchart TD
    A[POST /withdraw + Idempotency-Key] --> B[Validate key and amount > 0]
    B --> C{Replay?}
    C -- yes --> R[Return original, or 409 if payload differs]
    C -- no --> D[Lock account row FOR UPDATE]
    D --> E{Owner or staff? ACTIVE?}
    E -- no --> Y[403 or 422]
    E -- yes --> F{balance >= amount?}
    F -- no --> Z[422 INSUFFICIENT_BALANCE, rollback]
    F -- yes --> G[balance -= amount]
    G --> H[INSERT transaction and DEBIT entry]
    H --> I[COMPLETED, COMMIT]
```

## 7. Fund transfer sequence

```mermaid
sequenceDiagram
    participant C as Client
    participant API as TransactionController
    participant F as TransactionServiceImpl (no tx)
    participant P as TransactionProcessor (tx)
    participant DB as MySQL
    C->>API: POST /transfer (JWT, Idempotency-Key)
    API->>F: transfer()
    F->>P: transfer() BEGIN READ_COMMITTED
    P->>DB: SELECT transaction by user and key
    P->>DB: SELECT id of destination by account number
    P->>DB: SELECT account with lower id FOR UPDATE
    P->>DB: SELECT account with higher id FOR UPDATE
    P->>P: checks owner, both ACTIVE, balance >= amount
    P->>DB: INSERT transaction PENDING
    P->>DB: UPDATE sender (debit) and receiver (credit)
    P->>DB: INSERT DEBIT entry and CREDIT entry
    P->>DB: SUM debits equals SUM credits
    P->>DB: UPDATE transaction COMPLETED, COMMIT
    P-->>F: TransactionResponse
    F-->>C: 201 Created
    Note over F,P: Duplicate-key race: the loser rolls back, F re-reads the winner's row and returns it
```

## 8. Transaction lifecycle

```mermaid
stateDiagram-v2
    [*] --> PENDING: INSERT, claims idempotency key
    PENDING --> COMPLETED: balances and ledger written, COMMIT
    PENDING --> [*]: any failure, ROLLBACK
    COMPLETED --> [*]: never deleted or modified
```

`FAILED` exists in the enum and CHECK constraint for future use (for example recording rejected attempts for audit
through a REQUIRES_NEW transaction). Today a failed operation leaves no row, which makes retrying with the same key safe.

## 9. Exception handling flow

```mermaid
flowchart TD
    X[Exception thrown] --> A{Type}
    A -->|ApiException subclass| B[Its own status and code]
    A -->|Validation errors| C[400 with fieldErrors]
    A -->|Bad JSON, missing header, bad param| D[400]
    A -->|BadCredentials| E[401]
    A -->|Disabled or Locked| F[403]
    A -->|AccessDenied| G[403]
    A -->|Deadlock, lock timeout, optimistic lock| H[409 CONCURRENT_MODIFICATION, retry]
    A -->|DataIntegrityViolation| I[409 DATA_CONFLICT]
    A -->|anything else| J[500, logged server side only]
    B --> K[ApiResponse success=false + ErrorDetail]
    C --> K
    D --> K
    E --> K
    F --> K
    G --> K
    H --> K
    I --> K
    J --> K
```
