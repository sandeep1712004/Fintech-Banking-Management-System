package com.banking.config;

import com.banking.common.enums.RoleName;
import com.banking.customer.entity.User;
import com.banking.customer.repository.UserRepository;
import com.banking.role.service.RoleService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Creates the first ADMIN / BANK_MANAGER users at startup, but only when a password is supplied through
 * ADMIN_PASSWORD / MANAGER_PASSWORD. No default password exists anywhere in the source code.
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final RoleService roleService;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String managerEmail;
    private final String managerPassword;

    public DataInitializer(UserRepository userRepository, RoleService roleService, PasswordEncoder passwordEncoder,
                           @Value("${app.bootstrap.admin-email}") String adminEmail,
                           @Value("${app.bootstrap.admin-password}") String adminPassword,
                           @Value("${app.bootstrap.manager-email}") String managerEmail,
                           @Value("${app.bootstrap.manager-password}") String managerPassword) {
        this.userRepository = userRepository;
        this.roleService = roleService;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.managerEmail = managerEmail;
        this.managerPassword = managerPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        createStaffUser(adminEmail, adminPassword, RoleName.ADMIN);
        createStaffUser(managerEmail, managerPassword, RoleName.BANK_MANAGER);
    }

    private void createStaffUser(String email, String password, RoleName role) {
        if (password == null || password.isBlank()) {
            log.info("No password supplied for bootstrap {} user; skipping", role);
            return;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalized)) {
            return;
        }
        User user = new User();
        user.setEmail(normalized);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setEnabled(true);
        user.setRole(roleService.getRole(role));
        userRepository.save(user);
        log.info("Bootstrap {} user created: {}", role, normalized);
    }
}
