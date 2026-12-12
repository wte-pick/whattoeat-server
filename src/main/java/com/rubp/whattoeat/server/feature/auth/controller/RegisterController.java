package com.rubp.whattoeat.server.feature.auth.controller;

import com.rubp.whattoeat.server.feature.auth.model.CompleteRegistrationRequest;
import com.rubp.whattoeat.server.feature.auth.model.CompleteRegistrationResponse;
import com.rubp.whattoeat.server.feature.auth.model.StartEmailRegistrationRequest;
import com.rubp.whattoeat.server.feature.auth.model.StartRegistrationResponse;
import com.rubp.whattoeat.server.feature.auth.model.VerifyRegistrationRequest;
import com.rubp.whattoeat.server.feature.auth.service.RegisterService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts/register")
public class RegisterController {

    private final RegisterService registerService;

    public RegisterController(RegisterService registerService) {
        this.registerService = registerService;
    }

    @PostMapping("/start/email")
    public StartRegistrationResponse startRegistration(
            @Valid @RequestBody StartEmailRegistrationRequest request
    ) {
        return registerService.startRegistration(request);
    }

    @PostMapping("/verify/email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verifyRegistration(@Valid @RequestBody VerifyRegistrationRequest request) {
        registerService.verifyRegistration(request);
    }

    @PostMapping("/complete/email")
    @ResponseStatus(HttpStatus.CREATED)
    public CompleteRegistrationResponse completeRegistration(
            @Valid @RequestBody CompleteRegistrationRequest request
    ) {
        return registerService.completeRegistration(request);
    }
}
