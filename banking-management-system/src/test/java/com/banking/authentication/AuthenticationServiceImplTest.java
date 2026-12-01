package com.banking.authentication;

import com.banking.authentication.dto.LoginRequest;
import com.banking.authentication.dto.LoginResponse;
import com.banking.authentication.service.AuthenticationServiceImpl;
import com.banking.common.enums.RoleName;
import com.banking.common.exception.LoginPortalMismatchException;
import com.banking.security.CustomUserDetails;
import com.banking.security.jwt.JwtService;
import com.banking.testsupport.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceImplTest {

    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtService jwtService;

    private AuthenticationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AuthenticationServiceImpl(authenticationManager, jwtService);
        lenient().when(jwtService.getExpirationMs()).thenReturn(3600000L);
    }

    private void authenticateAs(CustomUserDetails user) {
        when(authenticationManager.authenticate(any()))
                .thenReturn(new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    @Test
    void customerLoginReturnsToken() {
        CustomUserDetails user = TestData.customerCaller(1L, 10L);
        authenticateAs(user);
        when(jwtService.generateToken(user)).thenReturn("jwt-token");

        LoginResponse response = service.login(new LoginRequest("user1@test.com", "Password@123"), RoleName.CUSTOMER);

        assertThat(response.accessToken()).isEqualTo("jwt-token");
        assertThat(response.role()).isEqualTo("CUSTOMER");
        assertThat(response.customerId()).isEqualTo(10L);
    }

    @Test
    void adminCanLogInOnAdminEndpoint() {
        CustomUserDetails admin = TestData.staffCaller();
        authenticateAs(admin);
        when(jwtService.generateToken(admin)).thenReturn("admin-token");

        LoginResponse response = service.login(new LoginRequest("admin@test.com", "Password@123"), RoleName.ADMIN);

        assertThat(response.role()).isEqualTo("ADMIN");
    }

    @Test
    void adminCannotUseManagerLoginEndpoint() {
        authenticateAs(TestData.staffCaller());

        assertThatThrownBy(() -> service.login(new LoginRequest("admin@test.com", "Password@123"), RoleName.BANK_MANAGER))
                .isInstanceOf(LoginPortalMismatchException.class);
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void managerCannotUseAdminLoginEndpoint() {
        CustomUserDetails manager = new CustomUserDetails(5L, "mgr@test.com", "h", RoleName.BANK_MANAGER, null, true);
        authenticateAs(manager);

        assertThatThrownBy(() -> service.login(new LoginRequest("mgr@test.com", "Password@123"), RoleName.ADMIN))
                .isInstanceOf(LoginPortalMismatchException.class);
    }

    @Test
    void staffCannotUseCustomerLoginEndpoint() {
        authenticateAs(TestData.staffCaller());

        assertThatThrownBy(() -> service.login(new LoginRequest("admin@test.com", "Password@123"), RoleName.CUSTOMER))
                .isInstanceOf(LoginPortalMismatchException.class);
    }

    @Test
    void badCredentialsPropagate() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(() -> service.login(new LoginRequest("user1@test.com", "wrong"), RoleName.CUSTOMER))
                .isInstanceOf(BadCredentialsException.class);
    }
}
