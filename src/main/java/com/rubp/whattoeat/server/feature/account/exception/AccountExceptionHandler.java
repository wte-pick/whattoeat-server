package com.rubp.whattoeat.server.feature.account.exception;

import com.rubp.whattoeat.server.core.error.ErrorResponse;
import com.rubp.whattoeat.server.core.error.ErrorResponseFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Order(0)
public class AccountExceptionHandler {

    private final ErrorResponseFactory errorResponseFactory;

    public AccountExceptionHandler(ErrorResponseFactory errorResponseFactory) {
        this.errorResponseFactory = errorResponseFactory;
    }

    @ExceptionHandler(AccountUnavailableException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ErrorResponse handleUnavailableAccount() {
        return errorResponseFactory.create(
                "ACCOUNT_UNAVAILABLE",
                "account.unavailable"
        );
    }

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleEmailAlreadyRegistered() {
        return errorResponseFactory.create(
                "EMAIL_ALREADY_REGISTERED",
                "account.email_already_registered"
        );
    }
}
