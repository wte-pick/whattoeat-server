package com.rubp.whattoeat.server.feature.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;

@Service
public class EmailVerificationCodeSender {

    private final JavaMailSender mailSender;
    private final MessageSource messageSource;
    private final String from;

    public EmailVerificationCodeSender(
            JavaMailSender mailSender,
            MessageSource messageSource,
            @Value("${app.mail.from}") String from
    ) {
        this.mailSender = mailSender;
        this.messageSource = messageSource;
        this.from = from;
    }

    public void sendVerificationCode(String email, String code, Duration ttl) {
        Locale locale = LocaleContextHolder.getLocale();
        String subject = messageSource.getMessage(
                "account.email.verification_subject",
                null,
                locale
        );
        String text = messageSource.getMessage(
                "account.email.verification_body",
                new Object[]{code, Long.toString(ttl.toMinutes())},
                locale
        );

        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject(subject);
        message.setText(text);
        mailSender.send(message);
    }
}
