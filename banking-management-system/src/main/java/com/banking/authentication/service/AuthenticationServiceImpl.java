package com.banking.authentication.service;

import com.banking.authentication.dto.LoginRequest;
import com.banking.authentication.dto.LoginResponse;
import com.banking.common.enums.RoleName;
import com.banking.common.exception.LoginPortalMismatchException;
import com.banking.security.CustomUserDetails;
import com.banking.security.jwt.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class AuthenticationServiceImpl implements AuthenticationService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthenticationServiceImpl(AuthenticationManager authenticationManager, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    /**
     * Step 1: Spring Security verifies email + BCrypt password (failures become 401/403 in GlobalExceptionHandler).
     * Step 2: only after the password is proven correct do we check the role belongs to this login endpoint,
     * so a wrong-endpoint answer never reveals whether an unauthenticated email exists.
     */
    @Override
    public LoginResponse login(LoginRequest request, RoleName requiredRole) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim().toLowerCase(Locale.ROOT), request.password()));
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        if (user.getRole() != requiredRole) {
            throw new LoginPortalMismatchException(requiredRole.name());
        }
        String token = jwtService.generateToken(user);
        return new LoginResponse(token, "Bearer", jwtService.getExpirationMs(),
                user.getUserId(), user.getUsername(), user.getRole().name(), user.getCustomerId());
    }
}
