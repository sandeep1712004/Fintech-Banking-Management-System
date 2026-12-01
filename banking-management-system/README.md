# Banking & Financial Management System

Spring Boot 3.2.5 / Java 17 / MySQL 8 / Spring Data JPA / Spring Security + JWT / Flyway / Swagger / JUnit 5 + Mockito.
A modular-monolith REST backend: customers, authentication, accounts, deposits, withdrawals, fund transfers,
a double-entry ledger, beneficiaries, transaction history, idempotency and concurrency control.

> Status: written to the specification and unit-tested by design, but it has **not yet been compiled or run by its author**
> (the build environment had no access to Maven Central). Step 8 below is your first real build; if anything fails,
> send the console output and it will be fixed.

## 1. Prerequisites

| Tool | Version | Check |
|---|---|---|
| JDK | 17 (Eclipse Temurin) | `java -version` |
| IntelliJ IDEA | Community or Ultimate | bundles Maven |
| MySQL Server | 8.x, running on port 3306 | MySQL Workbench connects |
| Maven (CLI only) | 3.9+ | `mvn -v` (not needed if you only use IntelliJ) |

Install JDK 17 from adoptium.net, MySQL Server + Workbench from the MySQL Installer, IntelliJ from jetbrains.com.
In IntelliJ: File > Project Structure > Project SDK = 17.

## 2. Create the database (optional)

The JDBC URL has `createDatabaseIfNotExist=true`, so `banking_db` is created automatically. To do it manually in
MySQL Workbench:

```sql
CREATE DATABASE banking_db CHARACTER SET utf8mb4;
```
Tables are created by Flyway migrations `V1`-`V6` on first start. Never edit an applied migration; add `V7__...`.

## 3. Import into IntelliJ

1. Extract `banking-management-system.zip`.
2. File > Open > select the folder containing `pom.xml` > Open as Project > Trust.
3. Wait for Maven to download dependencies (needs internet). Click the Maven "Reload All Projects" icon if needed.

## 4. Environment variables (nothing secret is stored in the repo)

Run > Edit Configurations > `BankingApplication` (create it by running the class once) > Environment variables:

| Variable | Required | Meaning |
|---|---|---|
| `DB_PASSWORD` | yes | MySQL password |
| `JWT_SECRET` | yes | random string, 32+ characters (the app refuses to start otherwise) |
| `ADMIN_PASSWORD` | optional | creates an ADMIN user `admin@bank.local` at startup |
| `MANAGER_PASSWORD` | optional | creates a BANK_MANAGER user `manager@bank.local` |
| `DB_USERNAME` (root), `DB_HOST` (localhost), `DB_PORT` (3306), `DB_NAME` (banking_db), `ADMIN_EMAIL`, `MANAGER_EMAIL` | no | overrides |

Example value: `DB_PASSWORD=yourpass;JWT_SECRET=change-this-to-a-long-random-string-123456;ADMIN_PASSWORD=Admin@12345`
See `.env.example`. Generate a secret with `openssl rand -base64 48`.

## 5. Run

* IntelliJ: run `com.banking.BankingApplication`, or
* Terminal (set the variables first): `mvn clean compile`, `mvn test`, `mvn spring-boot:run`

Expect "Started BankingApplication" and Flyway logging 6 applied migrations.

## 6. Try the API

* Swagger UI: http://localhost:8080/swagger-ui.html (login, click **Authorize**, paste the token)
* Postman: see `docs/api/api-reference.md` for every request and response.
  1. `POST /api/customers/register` 2. `POST /api/auth/login` 3. set `Authorization: Bearer <token>`
  4. `POST /api/accounts` 5. `POST /api/transactions/deposit` with header `Idempotency-Key: <any uuid>`
* Optional demo data: `docs/database/sample-data.sql` (customers `asha@demo.com` / `ravi@demo.com`, password `Password@123`).
* Staff actions need the users from step 4: log in with `POST /api/auth/admin/login` (admin) or `POST /api/auth/manager/login` (manager).

### Role permissions and separate logins

| Login endpoint | Who can use it |
|---|---|
| `POST /api/auth/login` | CUSTOMER only |
| `POST /api/auth/admin/login` | ADMIN only |
| `POST /api/auth/manager/login` | BANK_MANAGER only |

| Capability | CUSTOMER | BANK_MANAGER | ADMIN |
|---|---|---|---|
| Open accounts, deposit, withdraw, transfer, beneficiaries, update own profile | yes | no | no |
| View any customer, account or transaction (`/api/staff/**`, `GET /api/accounts/{id}`, history) | own only | yes | yes |
| Activate / deactivate accounts, change customer status | no | no | yes |
| Create staff users, change roles, enable/disable users, ledger audit (`/api/admin/**`, `/api/users/**`) | no | no | yes |

Roles are fixed (ADMIN, BANK_MANAGER, CUSTOMER). "Creating a role" means an admin creating a staff user with a role
(`POST /api/admin/users`) or changing a user's role (`PATCH /api/users/{id}/role`).

## 7. Tests

* `mvn test` runs the unit tests (Mockito) and the MySQL integration tests.
* Integration tests use a real MySQL schema `banking_test_db` (no H2, so locking and constraints behave like production).
  They run only when `DB_PASSWORD` is set and MySQL is reachable; otherwise they are **skipped, not failed**.
  Set `DB_PASSWORD` in the environment (or in IntelliJ's test run configuration) to run them.
* Covered: registration and duplicates, account creation, invalid account, deposit, negative deposit, withdrawal,
  insufficient balance, transfer, failed-transfer rollback, concurrent withdrawals, concurrent duplicate idempotency
  keys, unauthorised access, inactive accounts, unbalanced-ledger prevention.

## 8. First-build checklist

1. `mvn clean compile` succeeds. 2. `mvn test` is green. 3. App starts. 4. Swagger loads.
If Flyway/Hibernate validation fails at startup, send the exact message.

## 9. Project layout

```
com.banking
  config/          SecurityConfig, OpenApiConfig, JpaConfig, DataInitializer
  common/          enums, exception (+GlobalExceptionHandler), response envelope, util, validation, AuditableEntity
  security/        JWT service/filter, CustomUserDetails(+Service), 401/403 JSON handlers
  customer/ authentication/ account/ transaction/ ledger/ beneficiary/ role/
                   controller - service - repository - entity - dto - mapper (- validator)
src/main/resources db/migration/V1..V6, application*.yml, logback-spring.xml
docs/              architecture (diagrams), database, api, business-rules, interview-questions
```

## 10. Key design points

* `TransactionProcessor` is the only code that changes balances: one DB transaction per operation.
* Pessimistic row locks (`SELECT ... FOR UPDATE`), lock order by account id, `@Version` safety net, CHECK `balance >= 0`.
* Idempotency via `Idempotency-Key` + unique index + request hash; concurrent duplicates return the winner's result.
* Double-entry ledger lines are written with `Propagation.MANDATORY` and verified to balance before commit.
* Customers can only touch their own accounts; staff roles can act on all.

Read `docs/architecture/architecture.md` and `docs/architecture/concurrency-and-idempotency.md` first.

## 11. Known limits (honest list)

* No refresh tokens or token revocation; tokens live 1 hour (`JWT_EXPIRATION_MS`).
* Timestamps use the JVM's local time zone. Run the JVM and MySQL in one zone, or standardise on UTC.
* Deposits/withdrawals are single-sided ledger lines (no cash-account counter-entry).
* Failed attempts are rolled back and not stored (no failed-transaction audit trail).
* Beneficiary accounts at other banks are validated by format only.
* No Maven wrapper is included; IntelliJ's bundled Maven is used.
