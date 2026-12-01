package com.banking.authentication.service;

import com.banking.authentication.dto.LoginRequest;
import com.banking.authentication.dto.LoginResponse;
import com.banking.common.enums.RoleName;

public interface AuthenticationService {

    /** Authenticates and succeeds only if the user's role equals requiredRole (separate login per role). */
    LoginResponse login(LoginRequest request, RoleName requiredRole);
}
