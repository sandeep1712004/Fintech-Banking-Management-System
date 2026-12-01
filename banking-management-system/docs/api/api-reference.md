# REST API Reference

Base URL `http://localhost:8080`. Every response uses this envelope:

```json
{ "success": true, "message": "Deposit successful", "data": { }, "timestamp": "2026-11-28T10:15:30Z" }
```

Errors: `{ "success": false, "message": "...", "data": { "code": "INSUFFICIENT_BALANCE", "status": 422, "path": "/api/...", "fieldErrors": { } } }`

Authenticated endpoints need `Authorization: Bearer <token>`. Money endpoints also need `Idempotency-Key: <uuid>`.

## Customers

### POST /api/customers/register (public) -> 201
```json
{ "firstName": "Asha", "lastName": "Kumar", "email": "asha@example.com", "mobile": "9876543210",
  "dateOfBirth": "1995-05-20", "address": "Chennai", "password": "Password@123" }
```
Validation: names required (max 60); valid email; mobile = 10 digits starting 6-9; date of birth in the past and age >= 18;
password 8-64 chars with upper, lower, digit, special. Errors: 400 validation, 409 duplicate email/mobile.
Response `data`: `{ "id": 1, "firstName": "Asha", ..., "status": "ACTIVE", "createdAt": "...", "updatedAt": "..." }`

### GET /api/customers/{id} -> 200 (owner or staff; others 403; unknown 404)
### PUT /api/customers/{id} -> 200 (CUSTOMER, owner only; staff get 403)
```json
{ "firstName": "Asha", "lastName": "Kumar", "mobile": "9876543211", "address": "Chennai" }
```
### PATCH /api/customers/{id}/status -> 200 (ADMIN only; BANK_MANAGER gets 403)
```json
{ "status": "SUSPENDED" }
```
Values: ACTIVE, INACTIVE, SUSPENDED. A non-ACTIVE customer can no longer log in.

## Authentication

### POST /api/auth/login (public, CUSTOMER accounts only) -> 200
```json
{ "email": "asha@example.com", "password": "Password@123" }
```
`data`: `{ "accessToken": "eyJ...", "tokenType": "Bearer", "expiresInMs": 3600000, "userId": 2, "email": "...", "role": "CUSTOMER", "customerId": 1 }`
Errors: 400 validation, 401 bad credentials, 403 disabled account, 403 `WRONG_LOGIN_ENDPOINT` if an admin or manager uses this endpoint.

### POST /api/auth/admin/login (public endpoint, ADMIN accounts only) -> 200
### POST /api/auth/manager/login (public endpoint, BANK_MANAGER accounts only) -> 200
Same request body and response as the customer login. After the password is verified, a user whose role does not match
the endpoint gets **403**:
```json
{ "success": false, "message": "This login is only for ADMIN accounts; use the login endpoint for your role",
  "data": { "code": "WRONG_LOGIN_ENDPOINT", "status": 403, "path": "/api/auth/admin/login" } }
```
Staff users are created at startup (`ADMIN_PASSWORD`, `MANAGER_PASSWORD`) or by an admin with `POST /api/admin/users`.

## Accounts

### POST /api/accounts -> 201 (CUSTOMER only; staff get 403)
Body: `{ "accountType": "SAVINGS" }`. Types: SAVINGS, CURRENT.
`data`: `{ "id": 1, "accountNumber": "104839201847", "customerId": 1, "accountType": "SAVINGS", "status": "ACTIVE", "balance": 0.00, "createdAt": "..." }`
### GET /api/accounts -> 200 (customer: own accounts; ADMIN / BANK_MANAGER: `?customerId=1` required, view only)
### GET /api/accounts/{id} -> 200 (owner, ADMIN or BANK_MANAGER; another customer gets 403)
### GET /api/accounts/{id}/balance -> 200
`data`: `{ "accountId": 1, "accountNumber": "...", "balance": 2500.75, "currency": "INR", "asOf": "..." }`
### PATCH /api/accounts/{id}/activate | /deactivate -> 200 (ADMIN only; BANK_MANAGER gets 403)

## Transactions (header `Idempotency-Key`: 8-64 chars, letters/digits/-/_)

Deposit, withdraw and transfer are **CUSTOMER only** (staff get 403). History is available to the owner, ADMIN and BANK_MANAGER.

### POST /api/transactions/deposit -> 201
```json
{ "accountId": 1, "amount": 2500.75, "description": "Salary" }
```
### POST /api/transactions/withdraw -> 201
```json
{ "accountId": 1, "amount": 500.00, "description": "ATM" }
```
### POST /api/transactions/transfer -> 201
```json
{ "sourceAccountId": 1, "destinationAccountNumber": "104839201999", "amount": 10000.00, "description": "Rent" }
```
Amount: greater than 0, at most 2 decimals. Response `data`:
```json
{ "id": 7, "reference": "TXN20261128K3M9Q2W7ZP4A", "type": "TRANSFER", "status": "COMPLETED", "amount": 10000.00,
  "sourceAccountNumber": "104839201847", "destinationAccountNumber": "104839201999",
  "description": "Rent", "createdAt": "..." }
```
| Status | Code | When |
|---|---|---|
| 400 | VALIDATION_FAILED / INVALID_TRANSACTION / MISSING_HEADER / BAD_REQUEST | bad amount, missing or malformed Idempotency-Key, same sender and receiver |
| 403 | ACCESS_DENIED | account belongs to another customer |
| 404 | RESOURCE_NOT_FOUND | unknown account |
| 409 | IDEMPOTENCY_KEY_REUSED / CONCURRENT_MODIFICATION | key reused with a different request; deadlock or version conflict (retry) |
| 422 | INSUFFICIENT_BALANCE / ACCOUNT_INACTIVE | business rule violation |

Retrying with the same key and same body returns the original transaction and moves no money again.

### GET /api/transactions/{accountId} -> 200
Query: `type` (DEPOSIT|WITHDRAWAL|TRANSFER), `fromDate`, `toDate` (yyyy-MM-dd), `page` (0), `size` (20, max 100),
`sortBy` (createdAt|amount|type|status), `direction` (asc|desc).
`data`: `{ "content": [ { ..., "direction": "DEBIT" } ], "page": 0, "size": 20, "totalElements": 3, "totalPages": 1, "last": true }`

## Beneficiaries (CUSTOMER role only)

### POST /api/beneficiaries -> 201
```json
{ "name": "Ravi Iyer", "accountNumber": "104839201999", "bankName": "Demo Bank", "ifscCode": "DEMO0001234" }
```
Validation: account number 9-18 digits; IFSC like `ABCD0123456`. Internal accounts must be active and not your own. 409 if already present.
### GET /api/beneficiaries -> 200 (active ones) / GET /api/beneficiaries/{id}
### PUT /api/beneficiaries/{id} -> 200: `{ "name": "...", "bankName": "...", "ifscCode": "..." }` (account number is immutable)
### DELETE /api/beneficiaries/{id} -> 200 (soft delete)

## User roles (ADMIN only)

Find the user id first, then change the role. Staff accounts are created at startup via `ADMIN_PASSWORD` /
`MANAGER_PASSWORD`; customers register normally and start as CUSTOMER.

### GET /api/users?email=asha&page=0&size=20 -> 200
`data.content`: `[ { "id": 3, "email": "asha@example.com", "role": "CUSTOMER", "customerId": 1, "enabled": true, "createdAt": "..." } ]`
### GET /api/users/{id} -> 200
### PATCH /api/users/{id}/role -> 200
```json
{ "role": "BANK_MANAGER" }
```
Values: `ADMIN`, `BANK_MANAGER`, `CUSTOMER`. Response `data`: the updated user with `"role": "BANK_MANAGER"`, message `"User role updated"`.
Errors: 400 changing your own role, same role, or CUSTOMER for a user without a customer profile; 403 non-admin; 404 unknown user.
The new role applies immediately (permissions are re-read on every request); log in again to see it in the token response.

## Staff operations (ADMIN and BANK_MANAGER)

All `/api/staff/**` endpoints are read-only and return 403 for customers.

### GET /api/staff/dashboard -> 200
```json
{ "success": true, "message": "Dashboard retrieved",
  "data": { "totalCustomers": 10, "activeCustomers": 7, "inactiveCustomers": 2, "suspendedCustomers": 1,
            "totalAccounts": 12, "activeAccounts": 11, "inactiveAccounts": 1, "totalBalance": 125000.50,
            "transactionsToday": 9, "depositsToday": 4, "withdrawalsToday": 2, "transfersToday": 3,
            "volumeToday": 9000.00, "generatedAt": "2026-11-30T11:00:00.000000" } }
```
### GET /api/staff/customers?search=asha&status=ACTIVE&page=0&size=20 -> 200
`search` matches first name, last name, email or mobile (partial, case-insensitive). `data` is a page of customer objects.
### GET /api/staff/accounts?status=ACTIVE&type=SAVINGS&customerId=1&page=0&size=20 -> 200
All filters optional. `data` is a page of account objects (with balances).
### GET /api/staff/transactions -> 200
Query (all optional): `type`, `status`, `accountNumber` (matches source or destination), `fromDate`, `toDate` (yyyy-MM-dd),
`minAmount`, `maxAmount`, `page`, `size`. Newest first. 400 if fromDate is after toDate or minAmount exceeds maxAmount.
Example: `/api/staff/transactions?type=TRANSFER&accountNumber=104839201847&minAmount=1000&fromDate=2026-11-01`
### GET /api/staff/transactions/reference/{reference} -> 200
```json
{ "success": true, "message": "Transaction retrieved",
  "data": { "transaction": { "id": 3, "reference": "TXN20261128R8T2WQ5NHD7X", "type": "TRANSFER", "status": "COMPLETED",
                             "amount": 10000.00, "sourceAccountNumber": "104839201847",
                             "destinationAccountNumber": "107264850193", "createdAt": "..." },
            "ledgerEntries": [
              { "id": 5, "transactionReference": "TXN20261128R8T2WQ5NHD7X", "accountNumber": "104839201847",
                "entryType": "DEBIT", "amount": 10000.00, "balanceAfter": 40000.00, "createdAt": "..." },
              { "id": 6, "transactionReference": "TXN20261128R8T2WQ5NHD7X", "accountNumber": "107264850193",
                "entryType": "CREDIT", "amount": 10000.00, "balanceAfter": 30000.00, "createdAt": "..." } ] } }
```
404 if the reference does not exist. Staff accounts are view-only here. Activating or deactivating accounts and changing customer status are ADMIN-only actions.

## Administration (ADMIN only)

### POST /api/admin/users -> 201
```json
{ "email": "manager2@bank.local", "password": "Manager@12345", "role": "BANK_MANAGER" }
```
`role` must be `ADMIN` or `BANK_MANAGER` (400 for `CUSTOMER`). 409 if the email exists.
`data`: `{ "id": 7, "email": "manager2@bank.local", "role": "BANK_MANAGER", "customerId": null, "enabled": true, "createdAt": "..." }`
### PATCH /api/admin/users/{id}/enabled -> 200
```json
{ "enabled": false }
```
Message `"User disabled"` (or `"User enabled"`). 400 if you target yourself. A disabled user is rejected on the next request.
### GET /api/admin/audit/ledger -> 200
```json
{ "success": true, "message": "Ledger audit completed",
  "data": { "healthy": true, "balanceMismatches": [], "unbalancedTransfers": [], "completedWithoutEntries": [],
            "auditedAt": "2026-11-30T11:05:00.000000" } }
```
When something is wrong, `healthy` is `false` and the lists show the account, transfer or transaction reference involved (max 100 each).

## curl quick start
```bash
curl -X POST localhost:8080/api/customers/register -H "Content-Type: application/json" \
  -d '{"firstName":"Asha","lastName":"Kumar","email":"asha@example.com","mobile":"9876543210","dateOfBirth":"1995-05-20","address":"Chennai","password":"Password@123"}'
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"email":"asha@example.com","password":"Password@123"}' | python -c "import sys,json;print(json.load(sys.stdin)['data']['accessToken'])")
curl -X POST localhost:8080/api/accounts -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{"accountType":"SAVINGS"}'
```
