package com.banking.customer.repository;

import com.banking.customer.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    /** Fetches role and customer in one query (prevents N+1 / lazy-loading outside a transaction). */
    @Query("select u from User u join fetch u.role left join fetch u.customer where u.email = :email")
    Optional<User> findByEmailWithRoleAndCustomer(@Param("email") String email);

    @Query("select u from User u join fetch u.role left join fetch u.customer where u.id = :id")
    Optional<User> findByIdWithRoleAndCustomer(@Param("id") Long id);

    /** Pass an empty string to list everyone. */
    @Query(value = "select u from User u join fetch u.role left join fetch u.customer "
            + "where lower(u.email) like lower(concat('%', :email, '%'))",
            countQuery = "select count(u) from User u where lower(u.email) like lower(concat('%', :email, '%'))")
    Page<User> searchByEmail(@Param("email") String email, Pageable pageable);
}
