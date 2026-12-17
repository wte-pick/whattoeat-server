package com.rubp.whattoeat.server.feature.auth.controller;

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec;
import com.rubp.whattoeat.server.core.config.PasswordConfig;
import com.rubp.whattoeat.server.feature.account.domain.EmailCrypto;
import com.rubp.whattoeat.server.feature.account.exception.EmailAlreadyRegisteredException;
import com.rubp.whattoeat.server.feature.account.service.AccountService;
import com.rubp.whattoeat.server.feature.auth.config.SecurityConfig;
import com.rubp.whattoeat.server.feature.auth.data.EmailRateLimitRepository;
import com.rubp.whattoeat.server.feature.auth.data.EmailRegistrationSessionEntry;
import com.rubp.whattoeat.server.feature.auth.data.EmailRegistrationSessionRepository;
import com.rubp.whattoeat.server.feature.auth.data.RefreshTokenEntry;
import com.rubp.whattoeat.server.feature.auth.data.RefreshTokenRepository;
import com.rubp.whattoeat.server.feature.auth.domain.VerificationCodeHmac;
import com.rubp.whattoeat.server.feature.auth.model.CompleteRegistrationRequest;
import com.rubp.whattoeat.server.feature.auth.model.CompleteRegistrationResponse;
import com.rubp.whattoeat.server.feature.auth.model.StartEmailRegistrationRequest;
import com.rubp.whattoeat.server.feature.auth.model.VerifyRegistrationRequest;
import com.rubp.whattoeat.server.feature.auth.service.JwtTokenService;
import com.rubp.whattoeat.server.feature.auth.service.RegisterService;
import com.rubp.whattoeat.server.feature.auth.service.SessionTokenService;
import com.rubp.whattoeat.server.feature.auth.service.EmailVerificationCodeSender;
import com.rubp.whattoeat.server.feature.invitation.exception.InvalidInvitationCodeException;
import com.rubp.whattoeat.server.feature.invitation.service.InvitationService;
import com.rubp.whattoeat.server.testsupport.JwtTestKeys;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RegisterController.class)
@ActiveProfiles("test")
@Import({
    RegisterService.class,
    JwtTokenService.class,
    SessionTokenService.class,
    PasswordConfig.class,
    SecurityConfig.class
})
public class RegisterControllerTest {

    private static final long ACCOUNT_ID = 123L;
    private static final long INVITATION_ID = 456L;
    private static final String USERNAME = "user";
    private static final String PASSWORD = "password";
    private static final String EMAIL = "user@example.com";
    private static final String INVITATION_CODE = "ABCDEfGHIjkLMNoPQRST0w";
    private static final String SESSION_CODE = "aBCdEfGhIjkLMNoPQRsT1w";
    private static final String VERIFICATION_CODE = "123456";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper mapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EmailCrypto emailCrypto;

    @Autowired
    private VerificationCodeHmac verificationCodeHmac;

    @Autowired
    private Clock clock;

    @Autowired
    @Qualifier("jwtAccessDecoder")
    private JwtDecoder accessDecoder;

    @Autowired
    @Qualifier("jwtRefreshDecoder")
    private JwtDecoder refreshDecoder;

    @MockitoBean
    private AccountService accountService;

    @MockitoBean
    private InvitationService invitationService;

    @MockitoBean
    private EmailRateLimitRepository emailRateLimitRepository;

    @MockitoBean
    private EmailRegistrationSessionRepository emailRegistrationSessionRepository;

    @MockitoBean
    private EmailVerificationCodeSender emailVerificationCodeSender;

    @MockitoBean
    private RefreshTokenRepository refreshTokenRepository;

    @DynamicPropertySource
    static void jwtProperties(DynamicPropertyRegistry registry) throws Exception {
        JwtTestKeys keys = JwtTestKeys.generatePemKeyPair();
        registry.add("jwt.private-key-location", keys::privateKey);
        registry.add("jwt.public-key-location", keys::publicKey);
    }

    @Test
    public void startRegistration_shouldSendCodeAndReturnSessionCode() throws Exception {
        byte[] emailHmac = HexFormat.of().parseHex(
                "b1c6c4ebc9aa2434673f8e501752c5a5775adfe29a7079352cfd98a6284776ec"
        );
        when(invitationService.requireValidInvitationId(INVITATION_CODE)).thenReturn(INVITATION_ID);
        when(emailRateLimitRepository.tryStartCooldown(emailHmac)).thenReturn(true);
        when(emailRateLimitRepository.tryConsumeDailyLimit(emailHmac)).thenReturn(true);
        when(emailRateLimitRepository.tryConsumeGlobalDailyLimit()).thenReturn(true);

        var result = register("/start/email", new StartEmailRegistrationRequest(INVITATION_CODE, EMAIL))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));

        var codeCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailVerificationCodeSender).sendVerificationCode(eq(EMAIL), codeCaptor.capture(), eq(Duration.ofMinutes(10)));
        String sentCode = codeCaptor.getValue();
        assertTrue(sentCode.matches("[0-9]{6}"));

        var sessionCaptor = ArgumentCaptor.forClass(EmailRegistrationSessionEntry.class);
        verify(emailRegistrationSessionRepository).save(sessionCaptor.capture());
        EmailRegistrationSessionEntry session = sessionCaptor.getValue();
        result.andExpect(jsonPath("$.sessionCode").value(Base64UrlCodec.encode(session.getSessionCode())));
        assertEquals(INVITATION_ID, session.getInvitationId());
        assertArrayEquals(emailHmac, session.getEmailHmac());
        assertArrayEquals(
                verificationCodeHmac.computeForRegistration(session.getSessionCode(), sentCode),
                session.getVerificationCodeHmac()
        );
    }

    @Test
    public void startRegistration_shouldRejectInvalidInvitationCode() throws Exception {
        when(invitationService.requireValidInvitationId(INVITATION_CODE))
                .thenThrow(new InvalidInvitationCodeException());

        register("/start/email", new StartEmailRegistrationRequest(INVITATION_CODE, EMAIL))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INVITATION_CODE"))
                .andExpect(jsonPath("$.message").isNotEmpty());

        verifyNoInteractions(emailRateLimitRepository, emailVerificationCodeSender, emailRegistrationSessionRepository);
    }

    @Test
    public void startRegistration_shouldRejectEmailDuringCooldown() throws Exception {
        when(invitationService.requireValidInvitationId(INVITATION_CODE)).thenReturn(INVITATION_ID);
        when(emailRateLimitRepository.tryStartCooldown(emailCrypto.hmac(EMAIL))).thenReturn(false);

        register("/start/email", new StartEmailRegistrationRequest(INVITATION_CODE, EMAIL))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("EMAIL_COOLDOWN"));
        verifyNoInteractions(emailVerificationCodeSender, emailRegistrationSessionRepository);
    }

    @Test
    public void startRegistration_shouldRejectEmailExceedingDailyLimit() throws Exception {
        byte[] emailHmac = emailCrypto.hmac(EMAIL);
        when(invitationService.requireValidInvitationId(INVITATION_CODE)).thenReturn(INVITATION_ID);
        when(emailRateLimitRepository.tryStartCooldown(emailHmac)).thenReturn(true);
        when(emailRateLimitRepository.tryConsumeDailyLimit(emailHmac)).thenReturn(false);

        register("/start/email", new StartEmailRegistrationRequest(INVITATION_CODE, EMAIL))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("EMAIL_DAILY_LIMIT_EXCEEDED"))
                .andExpect(jsonPath("$.message").value("今日验证码发送次数已达上限，请明天再试"));

        verify(emailRateLimitRepository, never()).tryConsumeGlobalDailyLimit();
        verifyNoInteractions(emailVerificationCodeSender, emailRegistrationSessionRepository);
    }

    @Test
    public void startRegistration_shouldRejectEmailExceedingGlobalDailyLimit() throws Exception {
        byte[] emailHmac = emailCrypto.hmac(EMAIL);
        when(invitationService.requireValidInvitationId(INVITATION_CODE)).thenReturn(INVITATION_ID);
        when(emailRateLimitRepository.tryStartCooldown(emailHmac)).thenReturn(true);
        when(emailRateLimitRepository.tryConsumeDailyLimit(emailHmac)).thenReturn(true);
        when(emailRateLimitRepository.tryConsumeGlobalDailyLimit()).thenReturn(false);

        register("/start/email", new StartEmailRegistrationRequest(INVITATION_CODE, EMAIL))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("EMAIL_DAILY_LIMIT_EXCEEDED"))
                .andExpect(jsonPath("$.message").value("今日验证码发送次数已达上限，请明天再试"));

        verifyNoInteractions(emailVerificationCodeSender, emailRegistrationSessionRepository);
    }

    @Test
    public void verifyRegistration_shouldMarkSessionVerified() throws Exception {
        EmailRegistrationSessionEntry session = givenUnverifiedSession();

        register("/verify/email", new VerifyRegistrationRequest(SESSION_CODE, VERIFICATION_CODE))
                .andExpect(status().isNoContent());

        verify(accountService).requireEmailAvailable(session.getEmailHmac());
        assertTrue(session.isVerified());
    }

    @Test
    public void verifyRegistration_shouldRejectIncorrectVerificationCode() throws Exception {
        EmailRegistrationSessionEntry session = givenUnverifiedSession();

        register("/verify/email", new VerifyRegistrationRequest(SESSION_CODE, "654321"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_CODE"));
        assertFalse(session.isVerified());
        verifyNoInteractions(accountService);
    }

    @Test
    public void verifyRegistration_shouldRejectAlreadyRegisteredEmail() throws Exception {
        EmailRegistrationSessionEntry session = givenUnverifiedSession();
        doThrow(new EmailAlreadyRegisteredException())
                .when(accountService).requireEmailAvailable(session.getEmailHmac());

        register("/verify/email", new VerifyRegistrationRequest(SESSION_CODE, VERIFICATION_CODE))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"))
                .andExpect(jsonPath("$.message").isNotEmpty());

        assertFalse(session.isVerified());
    }

    @Test
    public void verifyRegistration_shouldRejectExpiredSession() throws Exception {
        EmailRegistrationSessionEntry session = givenUnverifiedSession(Instant.now(clock).minusSeconds(1));

        register("/verify/email", new VerifyRegistrationRequest(SESSION_CODE, VERIFICATION_CODE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REGISTRATION_SESSION"))
                .andExpect(jsonPath("$.message").value("注册会话无效或已过期"));

        assertFalse(session.isVerified());
        verifyNoInteractions(accountService);
    }

    @Test
    public void completeRegistration_shouldCreateAccountAndReturnSignedTokens() throws Exception {
        EmailRegistrationSessionEntry session = givenVerifiedSession();
        when(invitationService.consumeInvitation(INVITATION_ID)).thenReturn(true);
        when(accountService.createRegisteredAccount(anyString(), anyString(), any(), any(), any()))
                .thenReturn(ACCOUNT_ID);

        var result = register("/complete/email", new CompleteRegistrationRequest(SESSION_CODE, USERNAME, PASSWORD))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();

        CompleteRegistrationResponse response = mapper.readValue(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8),
                CompleteRegistrationResponse.class
        );
        assertEquals(Long.toString(ACCOUNT_ID), accessDecoder.decode(response.accessToken()).getSubject());
        assertEquals(Long.toString(ACCOUNT_ID), refreshDecoder.decode(response.refreshToken()).getSubject());

        var passwordHashCaptor = ArgumentCaptor.forClass(String.class);
        var refreshTokenCaptor = ArgumentCaptor.forClass(RefreshTokenEntry.class);
        var registrationWrites = inOrder(invitationService, accountService, refreshTokenRepository);
        registrationWrites.verify(invitationService).consumeInvitation(INVITATION_ID);
        registrationWrites.verify(accountService).createRegisteredAccount(
                eq(USERNAME), passwordHashCaptor.capture(), eq(session.getEmailCiphertext()),
                eq(session.getEmailHmac()), eq(Instant.now(clock))
        );
        registrationWrites.verify(refreshTokenRepository).save(refreshTokenCaptor.capture());
        assertTrue(passwordEncoder.matches(PASSWORD, passwordHashCaptor.getValue()));
        assertEquals(ACCOUNT_ID, refreshTokenCaptor.getValue().getAccountId());
    }

    @Test
    public void completeRegistration_shouldRejectEmailRegisteredAfterVerification() throws Exception {
        givenVerifiedSession();
        when(invitationService.consumeInvitation(INVITATION_ID)).thenReturn(true);
        when(accountService.createRegisteredAccount(anyString(), anyString(), any(), any(), any()))
                .thenThrow(new EmailAlreadyRegisteredException());

        register("/complete/email", new CompleteRegistrationRequest(SESSION_CODE, USERNAME, PASSWORD))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"));

        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    public void completeRegistration_shouldRejectUnavailableInvitation() throws Exception {
        givenVerifiedSession();
        when(invitationService.consumeInvitation(INVITATION_ID)).thenReturn(false);

        register("/complete/email", new CompleteRegistrationRequest(SESSION_CODE, USERNAME, PASSWORD))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INVITATION_CODE"));

        verify(invitationService).consumeInvitation(INVITATION_ID);
        verifyNoInteractions(accountService, refreshTokenRepository);
    }

    @Test
    public void completeRegistration_shouldAcceptUsernameAtMaxDisplaySize() throws Exception {
        String maxWidthUsername = "一二三四五六七八九十";
        EmailRegistrationSessionEntry session = givenVerifiedSession();
        when(invitationService.consumeInvitation(INVITATION_ID)).thenReturn(true);
        when(accountService.createRegisteredAccount(anyString(), anyString(), any(), any(), any()))
                .thenReturn(ACCOUNT_ID);

        register("/complete/email", new CompleteRegistrationRequest(SESSION_CODE, maxWidthUsername, PASSWORD))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));

        verify(accountService).createRegisteredAccount(
                eq(maxWidthUsername), anyString(), eq(session.getEmailCiphertext()),
                eq(session.getEmailHmac()), eq(Instant.now(clock))
        );
    }

    @Test
    public void completeRegistration_shouldRejectUsernameExceedingDisplaySize() throws Exception {
        for (String invalidUsername : new String[]{"a".repeat(21), "中".repeat(11), "a" + "\u0301".repeat(10)}) {
            register("/complete/email", new CompleteRegistrationRequest(SESSION_CODE, invalidUsername, PASSWORD))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                    .andExpect(jsonPath("$.message").value("请求参数无效"));
        }

        verifyNoInteractions(
                emailRegistrationSessionRepository, invitationService, accountService, refreshTokenRepository
        );
    }

    @Test
    public void completeRegistration_shouldTrimUsernameAndAllowInternalSpace() throws Exception {
        EmailRegistrationSessionEntry session = givenVerifiedSession();
        when(invitationService.consumeInvitation(INVITATION_ID)).thenReturn(true);
        when(accountService.createRegisteredAccount(anyString(), anyString(), any(), any(), any()))
                .thenReturn(ACCOUNT_ID);

        register(
                "/complete/email",
                Map.of("sessionCode", SESSION_CODE, "username", "  user name  ", "password", PASSWORD)
        )
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));

        verify(accountService).createRegisteredAccount(
                eq("user name"), anyString(), eq(session.getEmailCiphertext()),
                eq(session.getEmailHmac()), eq(Instant.now(clock))
        );
    }

    @Test
    public void completeRegistration_shouldRejectUsernameWithForbiddenCharacters() throws Exception {
        for (String invalidUsername : new String[]{"user\nname", "\u0000user", "user\u2028name", "user\uE000name"}) {
            register(
                    "/complete/email",
                    Map.of("sessionCode", SESSION_CODE, "username", invalidUsername, "password", PASSWORD)
            )
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                    .andExpect(jsonPath("$.message").value("请求参数无效"));
        }

        verifyNoInteractions(
                emailRegistrationSessionRepository, invitationService, accountService, refreshTokenRepository
        );
    }

    @Test
    public void completeRegistration_shouldRejectPasswordOutOfSizeRange() throws Exception {
        for (String invalidPassword : new String[]{"a".repeat(7), "a".repeat(129)}) {
            register(
                    "/complete/email",
                    new CompleteRegistrationRequest(SESSION_CODE, USERNAME, invalidPassword)
            )
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                    .andExpect(jsonPath("$.message").value("请求参数无效"));
        }

        verifyNoInteractions(
                emailRegistrationSessionRepository, invitationService, accountService, refreshTokenRepository
        );
    }

    @Test
    public void completeRegistration_shouldRejectUnknownSessionCode() throws Exception {
        byte[] sessionCode = Base64UrlCodec.decode(SESSION_CODE);
        when(emailRegistrationSessionRepository.findById(sessionCode)).thenReturn(Optional.empty());

        assertCompleteRegistrationRejected(
                status().isBadRequest(), "INVALID_REGISTRATION_SESSION", "注册会话无效或已过期"
        );

        verify(emailRegistrationSessionRepository).findById(sessionCode);
    }

    @Test
    public void completeRegistration_shouldRejectUnverifiedSession() throws Exception {
        givenUnverifiedSession();

        assertCompleteRegistrationRejected(
                status().isConflict(), "REGISTRATION_SESSION_NOT_VERIFIED", "请先完成邮箱验证"
        );
    }

    private void assertCompleteRegistrationRejected(
            ResultMatcher expectedStatus, String errorCode, String message
    ) throws Exception {
        register("/complete/email", new CompleteRegistrationRequest(SESSION_CODE, USERNAME, PASSWORD))
                .andExpect(expectedStatus)
                .andExpect(jsonPath("$.code").value(errorCode))
                .andExpect(jsonPath("$.message").value(message));

        verifyNoInteractions(invitationService, accountService, refreshTokenRepository);
    }

    private ResultActions register(String path, Object request) throws Exception {
        return mockMvc.perform(post("/api/accounts/register" + path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(request)));
    }

    private EmailRegistrationSessionEntry givenVerifiedSession() {
        EmailRegistrationSessionEntry session = givenUnverifiedSession();
        session.markVerified();
        return session;
    }

    private EmailRegistrationSessionEntry givenUnverifiedSession() {
        return givenUnverifiedSession(Instant.now(clock).plus(Duration.ofMinutes(5)));
    }

    private EmailRegistrationSessionEntry givenUnverifiedSession(Instant expiresAt) {
        byte[] sessionCode = Base64UrlCodec.decode(SESSION_CODE);
        var session = new EmailRegistrationSessionEntry(
                sessionCode,
                INVITATION_ID,
                emailCrypto.encrypt(EMAIL),
                emailCrypto.hmac(EMAIL),
                HexFormat.of().parseHex(
                        "3751079a6f75532a7e12917ed97aea53b192f4fdfee2930ec57c653610bf901b"
                ),
                expiresAt
        );
        when(emailRegistrationSessionRepository.findById(sessionCode)).thenReturn(Optional.of(session));
        return session;
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    static class TestConfig {

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.now(), ZoneOffset.UTC);
        }

        @Bean
        EmailCrypto emailCrypto() {
            byte[] encryptionKey = new byte[32];
            return new EmailCrypto(
                    new ByteArrayResource(Base64.getEncoder().encode(encryptionKey)),
                    hmacKeyResource()
            );
        }

        @Bean
        VerificationCodeHmac verificationCodeHmac() {
            return new VerificationCodeHmac(hmacKeyResource());
        }

        private ByteArrayResource hmacKeyResource() {
            byte[] hmacKey = new byte[32];
            hmacKey[0] = 1;
            return new ByteArrayResource(Base64.getEncoder().encode(hmacKey));
        }
    }
}
