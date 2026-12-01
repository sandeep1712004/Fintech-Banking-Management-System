package com.banking.common.exception;

import org.springframework.http.HttpStatus;

/** Thrown after the credentials were verified but the user's role does not belong to this login endpoint. */
public class LoginPortalMismatchException extends ApiException {

    public LoginPortalMismatchException(String requiredRole) {
        super(HttpStatus.FORBIDDEN, "WRONG_LOGIN_ENDPOINT",
                "This login is only for " + requiredRole + " accounts; use the login endpoint for your role");
    }
}
