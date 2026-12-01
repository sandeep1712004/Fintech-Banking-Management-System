package com.banking.security;

import com.banking.common.enums.CustomerStatus;
import com.banking.common.enums.RoleName;
import com.banking.customer.entity.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/** Authenticated principal carried in the SecurityContext (and injected via @AuthenticationPrincipal). */
public class CustomUserDetails implements UserDetails {

    private final Long userId;
    private final String email;
    private final String passwordHash;
    private final RoleName role;
    private final Long customerId;
    private final boolean enabled;

    public CustomUserDetails(Long userId, String email, String passwordHash, RoleName role,
                             Long customerId, boolean enabled) {
        this.userId = userId;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.customerId = customerId;
        this.enabled = enabled;
    }

    /** Expects role (and customer, for CUSTOMER users) to be already fetched. */
    public static CustomUserDetails from(User user) {
        boolean customerActive = user.getCustomer() == null
                || user.getCustomer().getStatus() == CustomerStatus.ACTIVE;
        Long customerId = user.getCustomer() == null ? null : user.getCustomer().getId();
        return new CustomUserDetails(user.getId(), user.getEmail(), user.getPasswordHash(),
                user.getRole().getName(), customerId, user.isEnabled() && customerActive);
    }

    public Long getUserId() {
        return userId;
    }

    public RoleName getRole() {
        return role;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public boolean isStaff() {
        return role == RoleName.ADMIN || role == RoleName.BANK_MANAGER;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
