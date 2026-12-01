package com.banking.staff.specification;

import com.banking.account.entity.Account;
import com.banking.common.enums.AccountStatus;
import com.banking.common.enums.AccountType;
import com.banking.common.enums.CustomerStatus;
import com.banking.common.enums.TransactionStatus;
import com.banking.common.enums.TransactionType;
import com.banking.customer.entity.Customer;
import com.banking.transaction.entity.BankTransaction;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Builds optional-filter queries; a null/blank filter simply adds no condition. */
public final class StaffSpecifications {

    private StaffSpecifications() {
    }

    public static Specification<Customer> customers(String search, CustomerStatus status) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (search != null && !search.isBlank()) {
                String like = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.<String>get("firstName")), like),
                        cb.like(cb.lower(root.<String>get("lastName")), like),
                        cb.like(cb.lower(root.<String>get("email")), like),
                        cb.like(root.<String>get("mobile"), like)));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<Account> accounts(AccountStatus status, AccountType type, Long customerId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (type != null) {
                predicates.add(cb.equal(root.get("accountType"), type));
            }
            if (customerId != null) {
                predicates.add(cb.equal(root.<Long>get("customerId"), customerId));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<BankTransaction> transactions(TransactionType type, TransactionStatus status,
                                                              String accountNumber, LocalDateTime from,
                                                              LocalDateTime to, BigDecimal minAmount,
                                                              BigDecimal maxAmount) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (type != null) {
                predicates.add(cb.equal(root.get("type"), type));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (accountNumber != null && !accountNumber.isBlank()) {
                Join<BankTransaction, Account> source = root.join("sourceAccount", JoinType.LEFT);
                Join<BankTransaction, Account> destination = root.join("destinationAccount", JoinType.LEFT);
                String number = accountNumber.trim();
                predicates.add(cb.or(
                        cb.equal(source.<String>get("accountNumber"), number),
                        cb.equal(destination.<String>get("accountNumber"), number)));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<LocalDateTime>get("createdAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.<LocalDateTime>get("createdAt"), to));
            }
            if (minAmount != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<BigDecimal>get("amount"), minAmount));
            }
            if (maxAmount != null) {
                predicates.add(cb.lessThanOrEqualTo(root.<BigDecimal>get("amount"), maxAmount));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
