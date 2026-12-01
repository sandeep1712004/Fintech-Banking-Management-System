# Banking & Financial Management System

A secure REST backend for retail banking, built with **Java 17, Spring Boot 3, MySQL 8 and JWT**. Customers register, open accounts, deposit, withdraw, transfer money and manage beneficiaries. Bank staff (admin and bank manager) get separate logins and role-restricted back-office APIs.

![Java](https://img.shields.io/badge/Java-17-orange) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.5-brightgreen) ![MySQL](https://img.shields.io/badge/MySQL-8-blue) ![Maven](https://img.shields.io/badge/Build-Maven-red) ![License](https://img.shields.io/badge/License-MIT-lightgrey)

## Highlights

- **Safe money movement:** every deposit, withdrawal and transfer is one ACID database transaction.
- **Concurrency control:** pessimistic row locks (`SELECT ... FOR UPDATE`), deadlock-safe lock ordering for transfers, and `@Version` optimistic locking as a safety net.
- **Idempotency keys:** retried or duplicate requests never create duplicate transactions, even when sent concurrently.
- **Double-entry ledger:** every transfer writes a DEBIT and a CREDIT line that are verified to balance before commit; an admin audit endpoint re-checks the books.
- **Role-based security:** JWT authentication, BCrypt passwords, and a separate login endpoint for customers, admins and bank managers.
- **Production practices:** Flyway migrations, DTOs, global exception handling with one response envelope, pagination, Swagger/OpenAPI docs, unit and MySQL integration tests.

## Tech stack

| Area | Technology |
|---|---|
| Language / framework | Java 17, Spring Boot 3.2.5 |
| Persistence | Spring Data JPA, Hibernate, MySQL 8 (InnoDB) |
| Migrations | Flyway |
| Security | Spring Security, JWT (jjwt), BCrypt |
| Validation | Jakarta Bean Validation (plus custom validators) |
| API docs | springdoc OpenAPI / Swagger UI |
| Testing | JUnit 5, Mockito, Spring Test (MockMvc) |
| Build | Maven |

## Architecture

Modular monolith, organised by feature (`customer`, `account`, `transaction`, `ledger`, `beneficiary`, `staff`, `admin`, ...). Each feature follows the same layers:

```
Client -> Controller -> Service -> Repository -> Hibernate/JPA -> MySQL
          (HTTP, DTOs)  (rules, @Transactional)   (queries, locks)
```

### Transfer flow

```mermaid
sequenceDiagram
    participant C as Client
    participant S as Service layer
    participant DB as MySQL
    C->>S: POST /transfer (JWT + Idempotency-Key)
    S->>DB: BEGIN, check idempotency key
    S->>DB: lock both accounts FOR UPDATE (lowest id first)
    S->>S: owner? active? enough balance?
    S->>DB: INSERT transaction, UPDATE both balances
    S->>DB: INSERT DEBIT + CREDIT ledger entries
    S->>DB: verify debits = credits, COMMIT
    S-->>C: 201 Created
```

### Database

Seven tables managed by Flyway migrations: `customers`, `users`, `roles`, `accounts`, `transactions`, `transaction_entries`, `beneficiaries`. Money is stored as `DECIMAL(19,2)` and mapped to `BigDecimal`; CHECK constraints enforce `balance >= 0` and `amount > 0`.

```mermaid
erDiagram
    customers ||--o| users : "login identity"
    roles ||--o{ users : "has role"
    customers ||--o{ accounts : owns
    customers ||--o{ beneficiaries : keeps
    accounts ||--o{ transactions : "source or destination"
    transactions ||--|{ transaction_entries : "ledger lines"
    accounts ||--o{ transaction_entries : "posted to"
```

More diagrams and design notes are in [`docs/architecture`](docs/architecture).

## Roles and logins

| Role | Login endpoint | Can do |
|---|---|---|
| CUSTOMER | `POST /api/auth/login` | Own profile, accounts, deposits, withdrawals, transfers, beneficiaries |
| BANK_MANAGER | `POST /api/auth/manager/login` | View customers, accounts and transactions (read-only back office) |
| ADMIN | `POST /api/auth/admin/login` | Everything the manager can, plus activate/deactivate accounts, change customer status, create staff users, change roles, enable/disable users, ledger audit |

Using the wrong login endpoint for a role returns `403 WRONG_LOGIN_ENDPOINT`.

## API overview (33 endpoints)

| Group | Endpoints |
|---|---|
| Authentication | `POST /api/auth/login`, `POST /api/auth/admin/login`, `POST /api/auth/manager/login` |
| Customers | `POST /api/customers/register`, `GET /api/customers/{id}`, `PUT /api/customers/{id}`, `PATCH /api/customers/{id}/status` (admin) |
| Accounts | `POST /api/accounts`, `GET /api/accounts`, `GET /api/accounts/{id}`, `GET /api/accounts/{id}/balance`, `PATCH /api/accounts/{id}/activate` (admin), `PATCH /api/accounts/{id}/deactivate` (admin) |
| Transactions | `POST /api/transactions/deposit`, `POST /api/transactions/withdraw`, `POST /api/transactions/transfer`, `GET /api/transactions/{accountId}` |
| Beneficiaries | `POST /api/beneficiaries`, `GET /api/beneficiaries`, `GET /api/beneficiaries/{id}`, `PUT /api/beneficiaries/{id}`, `DELETE /api/beneficiaries/{id}` |
| Staff (admin + manager) | `GET /api/staff/dashboard`, `GET /api/staff/customers`, `GET /api/staff/accounts`, `GET /api/staff/transactions`, `GET /api/staff/transactions/reference/{reference}` |
| Admin | `POST /api/admin/users`, `PATCH /api/admin/users/{id}/enabled`, `GET /api/admin/audit/ledger` |
| Users and roles (admin) | `GET /api/users`, `GET /api/users/{id}`, `PATCH /api/users/{id}/role` |

Deposit, withdraw and transfer require an `Idempotency-Key` header. Full request/response examples: [`docs/api/api-reference.md`](docs/api/api-reference.md). Interactive docs: Swagger UI after startup.

All responses share one envelope:

```json
{ "success": true, "message": "Deposit successful", "data": { }, "timestamp": "2026-12-01T04:45:30Z" }
```

## Getting started

### Prerequisites

- JDK **17** (Eclipse Temurin recommended; newer JDKs may break some dependencies)
- MySQL Server 8.x running on port 3306
- IntelliJ IDEA (bundled Maven) or Maven 3.9+

### 1. Clone

```bash
git clone https://github.com/<your-username>/banking-management-system.git
cd banking-management-system
```

### 2. Configure environment variables

Nothing secret is stored in the repository; the app will not start without these.

| Variable | Required | Purpose |
|---|---|---|
| `DB_PASSWORD` | yes | MySQL password |
| `JWT_SECRET` | yes | Random string, at least 32 characters |
| `ADMIN_PASSWORD` | recommended | Creates `admin@bank.local` (ADMIN) on first start |
| `MANAGER_PASSWORD` | recommended | Creates `manager@bank.local` (BANK_MANAGER) on first start |
| `DB_USERNAME`, `DB_HOST`, `DB_PORT`, `DB_NAME` | no | Defaults: `root`, `localhost`, `3306`, `banking_db` |

The database `banking_db` is created automatically and Flyway creates the tables on first start.

**IntelliJ:** Run > Edit Configurations > BankingApplication > Environment variables:
```
DB_PASSWORD=your-password;JWT_SECRET=a-random-string-of-32-or-more-characters;ADMIN_PASSWORD=Admin@12345;MANAGER_PASSWORD=Manager@12345
```

**Terminal (PowerShell):**
```powershell
$env:DB_PASSWORD="your-password"; $env:JWT_SECRET="a-random-string-of-32-or-more-characters"
$env:ADMIN_PASSWORD="Admin@12345"; $env:MANAGER_PASSWORD="Manager@12345"
mvn spring-boot:run
```

**Terminal (bash):**
```bash
export DB_PASSWORD=your-password JWT_SECRET=a-random-string-of-32-or-more-characters
export ADMIN_PASSWORD=Admin@12345 MANAGER_PASSWORD=Manager@12345
mvn spring-boot:run
```

### 3. Run

Run `com.banking.BankingApplication` in IntelliJ, or use `mvn spring-boot:run`. Then open <http://localhost:8080/swagger-ui.html>.

### 4. Get a token and call the API

```bash
# customer registers and logs in
curl -X POST localhost:8080/api/customers/register -H "Content-Type: application/json" \
  -d '{"firstName":"Asha","lastName":"Kumar","email":"asha@example.com","mobile":"9876543210","dateOfBirth":"1995-05-20","address":"Chennai","password":"Password@123"}'

curl -X POST localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"email":"asha@example.com","password":"Password@123"}'

# admin / manager login
curl -X POST localhost:8080/api/auth/admin/login   -H "Content-Type: application/json" -d '{"email":"admin@bank.local","password":"Admin@12345"}'
curl -X POST localhost:8080/api/auth/manager/login -H "Content-Type: application/json" -d '{"email":"manager@bank.local","password":"Manager@12345"}'
```

Send the returned `accessToken` as `Authorization: Bearer <token>`. Tokens last one hour.

Optional demo data: [`docs/database/sample-data.sql`](docs/database/sample-data.sql).

## Testing

```bash
mvn test
```

- **Unit tests** (JUnit 5 + Mockito) cover registration, authentication and role separation, accounts, deposit/withdraw/transfer rules, idempotency, ledger balance checks, beneficiaries, staff and admin services.
- **Integration tests** run against a real MySQL schema (`banking_test_db`, no H2) so locking and constraints behave like production. They cover transfer rollback, concurrent withdrawals, concurrent duplicate idempotency keys, and role permissions over HTTP. They run only when `DB_PASSWORD` is set and MySQL is reachable, otherwise they are skipped.

## Project structure

```
src/main/java/com/banking
  config/        security, OpenAPI, JPA auditing, startup staff users
  common/        enums, exceptions, response envelope, utilities, validators
  security/      JWT service and filter, user details
  customer/ authentication/ account/ transaction/ ledger/ beneficiary/ role/ staff/ admin/
                 controller - service - repository - entity - dto - mapper
src/main/resources
  db/migration/  Flyway scripts V1..V6
docs/            architecture diagrams, API reference, business rules, performance notes
```

## Business rules enforced

Amounts must be positive and have at most 2 decimals; balances can never go negative; inactive accounts cannot transact; sender and receiver must differ; a transfer's debit and credit succeed or fail together; duplicate requests never double-process; customers can only touch their own accounts; financial records are never deleted. See [`docs/business-rules`](docs/business-rules/business-rules.md) for where each rule is enforced.

## Screenshots

Add screenshots here after running the app (Swagger UI, a Postman transfer, the ledger audit response):

```
docs/screenshots/swagger.png
docs/screenshots/transfer.png
```

## Known limitations

- Tokens are not revocable and there are no refresh tokens (1-hour expiry).
- Timestamps use the JVM's local time zone.
- Deposits and withdrawals are single-sided ledger lines (no cash-account counter-entry).
- Failed attempts are rolled back and not stored.
- Beneficiary accounts at other banks are validated by format only.

## License

MIT. Add a `LICENSE` file before publishing.

## Author

`<your-name>` - [GitHub](https://github.com/<your-username>) - [LinkedIn](https://www.linkedin.com/in/<your-profile>)
