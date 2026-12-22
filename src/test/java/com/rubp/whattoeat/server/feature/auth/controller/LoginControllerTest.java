package com.rubp.whattoeat.server.feature.auth.controller;

import com.rubp.whattoeat.server.feature.account.domain.AuthenticatedAccount;
import com.rubp.whattoeat.server.feature.account.domain.EmailCrypto;
import com.rubp.whattoeat.server.feature.account.domain.Role;
import com.rubp.whattoeat.server.feature.account.exception.AccountUnavailableException;
import com.rubp.whattoeat.server.feature.account.service.AccountService;
import com.rubp.whattoeat.server.feature.auth.config.SecurityConfig;
import com.rubp.whattoeat.server.feature.auth.data.EmailRateLimitRepository;
import com.rubp.whattoeat.server.feature.auth.data.RefreshTokenEntry;
import com.rubp.whattoeat.server.feature.auth.data.RefreshTokenRepository;
import com.rubp.whattoeat.server.feature.auth.data.VerificationCodeLoginSessionRepository;
import com.rubp.whattoeat.server.feature.auth.domain.VerificationCodeHmac;
import com.rubp.whattoeat.server.feature.auth.model.LoginResponse;
import com.rubp.whattoeat.server.feature.auth.service.EmailVerificationCodeSender;
import com.rubp.whattoeat.server.feature.auth.service.JwtTokenService;
import com.rubp.whattoeat.server.feature.auth.service.LoginService;
import com.rubp.whattoeat.server.feature.auth.service.SessionTokenService;
import com.rubp.whattoeat.server.testsupport.JwtTestKeys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = LoginController.class)
@ActiveProfiles("test")
@Import({
    LoginService.class,
    JwtTokenService.class,
    SessionTokenService.class,
    SecurityConfig.class
})
public class LoginControllerTest {

    private static final long ACCOUNT_ID = 123L;
    private static final String LOGIN_PATH = "/api/auth/login/password";
    private static final String START_VERIFICATION_CODE_PATH = "/api/auth/login/start/verification-code";
    private static final String COMPLETE_VERIFICATION_CODE_PATH = "/api/auth/login/complete/verification-code";
    private static final String EMAIL = "user@example.com";
    private static final String NICKNAME = "user";
    private static final String PASSWORD = "password";
    private static final String VERIFICATION_CODE = "123456";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JsonMapper mapper;

    @Autowired
    private JwtTokenService jwtTokenService;

    @Autowired
    @Qualifier("jwtAccessDecoder")
    private JwtDecoder accessDecoder;

    @Autowired
    @Qualifier("jwtRefreshDecoder")
    private JwtDecoder refreshDecoder;

    @Autowired
    private EmailCrypto emailCrypto;

    @Autowired
    private VerificationCodeHmac verificationCodeHmac;

    @MockitoBean
    private AccountService accountService;

    @MockitoBean
    private RefreshTokenRepository refreshTokenRepository;

    @MockitoBean
    private EmailRateLimitRepository emailRateLimitRepository;

    @MockitoBean
    private VerificationCodeLoginSessionRepository verificationCodeLoginSessionRepository;

    @MockitoBean
    private EmailVerificationCodeSender emailVerificationCodeSender;

    @DynamicPropertySource
    static void jwtProperties(DynamicPropertyRegistry registry) throws Exception {
        JwtTestKeys keys = JwtTestKeys.generatePemKeyPair();
        registry.add("jwt.private-key-location", keys::privateKey);
        registry.add("jwt.public-key-location", keys::publicKey);
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    public void login_shouldReturnSignedTokensUsingEmail(Role role) throws Exception {
        when(accountService.verifyCredentials(EMAIL, PASSWORD))
                .thenReturn(new AuthenticatedAccount(ACCOUNT_ID, role));

        var result = login(EMAIL)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();

        assertSignedTokens(result, role);
        verify(accountService).verifyCredentials(EMAIL, PASSWORD);
    }

    @Test
    public void login_shouldRejectNickname() throws Exception {
        login(NICKNAME)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        verifyNoInteractions(accountService, refreshTokenRepository);
    }

    @Test
    public void login_shouldRejectLegacyIdentifierField() throws Exception {
        mockMvc.perform(post(LOGIN_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("identifier", EMAIL, "password", PASSWORD))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        verifyNoInteractions(accountService, refreshTokenRepository);
    }

    @Test
    public void login_shouldRejectPasswordOutOfSizeRange() throws Exception {
        for (String invalidPassword : new String[]{"a".repeat(7), "a".repeat(129)}) {
            mockMvc.perform(post(LOGIN_PATH)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(Map.of("email", EMAIL, "password", invalidPassword))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                    .andExpect(jsonPath("$.message").value("请求参数无效"));
        }

        verifyNoInteractions(accountService, refreshTokenRepository);
    }

    @Test
    public void login_shouldRejectInvalidCredentials() throws Exception {
        when(accountService.verifyCredentials(EMAIL, PASSWORD))
                .thenThrow(new BadCredentialsException("Invalid email or password"));

        login(EMAIL)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("邮箱或密码错误"));

        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    public void login_shouldRejectUnavailableAccount() throws Exception {
        when(accountService.verifyCredentials(EMAIL, PASSWORD)).thenThrow(new AccountUnavailableException());

        login(EMAIL)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value("当前账号不可用"));

        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    public void startVerificationCodeLogin_shouldSendCodeAndSaveSessionForRegisteredEmail() throws Exception {
        byte[] emailHmac = emailCrypto.hmac(EMAIL);
        when(emailRateLimitRepository.tryStartCooldown(emailHmac)).thenReturn(true);
        when(emailRateLimitRepository.tryConsumeDailyLimit(emailHmac)).thenReturn(true);
        when(accountService.isEmailRegistered(emailHmac)).thenReturn(true);
        when(emailRateLimitRepository.tryConsumeGlobalDailyLimit()).thenReturn(true);

        startVerificationCodeLogin("  " + EMAIL + "  ").andExpect(status().isNoContent());

        var codeCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailVerificationCodeSender)
                .sendVerificationCode(eq(EMAIL), codeCaptor.capture(), eq(Duration.ofMinutes(10)));
        String sentCode = codeCaptor.getValue();
        assertTrue(sentCode.matches("[0-9]{6}"));
        verify(verificationCodeLoginSessionRepository)
                .save(eq(emailHmac), eq(verificationCodeHmac.computeForLogin(emailHmac, sentCode)));
    }

    @Test
    public void startVerificationCodeLogin_shouldSilentlyReturnNoContentForUnregisteredEmail() throws Exception {
        byte[] emailHmac = emailCrypto.hmac(EMAIL);
        when(emailRateLimitRepository.tryStartCooldown(emailHmac)).thenReturn(true);
        when(emailRateLimitRepository.tryConsumeDailyLimit(emailHmac)).thenReturn(true);
        when(accountService.isEmailRegistered(emailHmac)).thenReturn(false);

        startVerificationCodeLogin(EMAIL).andExpect(status().isNoContent());

        verify(emailRateLimitRepository, never()).tryConsumeGlobalDailyLimit();
        verifyNoInteractions(emailVerificationCodeSender, verificationCodeLoginSessionRepository);
    }

    @Test
    public void startVerificationCodeLogin_shouldRejectDuringCooldown() throws Exception {
        when(emailRateLimitRepository.tryStartCooldown(emailCrypto.hmac(EMAIL))).thenReturn(false);

        startVerificationCodeLogin(EMAIL)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("EMAIL_COOLDOWN"));

        verify(emailRateLimitRepository, never()).tryConsumeDailyLimit(any());
        verifyNoInteractions(accountService, emailVerificationCodeSender, verificationCodeLoginSessionRepository);
    }

    @Test
    public void startVerificationCodeLogin_shouldRejectExceedingDailyLimit() throws Exception {
        byte[] emailHmac = emailCrypto.hmac(EMAIL);
        when(emailRateLimitRepository.tryStartCooldown(emailHmac)).thenReturn(true);
        when(emailRateLimitRepository.tryConsumeDailyLimit(emailHmac)).thenReturn(false);

        startVerificationCodeLogin(EMAIL)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("EMAIL_DAILY_LIMIT_EXCEEDED"))
                .andExpect(jsonPath("$.message").value("今日验证码发送次数已达上限，请明天再试"));

        verify(emailRateLimitRepository, never()).tryConsumeGlobalDailyLimit();
        verifyNoInteractions(accountService, emailVerificationCodeSender, verificationCodeLoginSessionRepository);
    }

    @Test
    public void startVerificationCodeLogin_shouldRejectExceedingGlobalDailyLimit() throws Exception {
        byte[] emailHmac = emailCrypto.hmac(EMAIL);
        when(emailRateLimitRepository.tryStartCooldown(emailHmac)).thenReturn(true);
        when(emailRateLimitRepository.tryConsumeDailyLimit(emailHmac)).thenReturn(true);
        when(accountService.isEmailRegistered(emailHmac)).thenReturn(true);
        when(emailRateLimitRepository.tryConsumeGlobalDailyLimit()).thenReturn(false);

        startVerificationCodeLogin(EMAIL)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("EMAIL_DAILY_LIMIT_EXCEEDED"))
                .andExpect(jsonPath("$.message").value("今日验证码发送次数已达上限，请明天再试"));

        verifyNoInteractions(emailVerificationCodeSender, verificationCodeLoginSessionRepository);
    }

    @Test
    public void startVerificationCodeLogin_shouldRejectInvalidEmail() throws Exception {
        startVerificationCodeLogin(NICKNAME)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        verifyNoInteractions(emailRateLimitRepository, accountService, emailVerificationCodeSender,
                verificationCodeLoginSessionRepository);
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    public void completeVerificationCodeLogin_shouldReturnSignedTokens(Role role) throws Exception {
        byte[] emailHmac = emailCrypto.hmac(EMAIL);
        byte[] codeHmac = verificationCodeHmac.computeForLogin(emailHmac, VERIFICATION_CODE);
        when(verificationCodeLoginSessionRepository.deleteIfMatches(emailHmac, codeHmac)).thenReturn(true);
        when(accountService.requireActiveAccountByEmailHmac(emailHmac))
                .thenReturn(new AuthenticatedAccount(ACCOUNT_ID, role));

        var result = completeVerificationCodeLogin("  " + EMAIL + "  ", VERIFICATION_CODE)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();

        assertSignedTokens(result, role);
    }

    @Test
    public void completeVerificationCodeLogin_shouldRejectInvalidVerificationCode() throws Exception {
        byte[] emailHmac = emailCrypto.hmac(EMAIL);
        byte[] codeHmac = verificationCodeHmac.computeForLogin(emailHmac, VERIFICATION_CODE);
        when(verificationCodeLoginSessionRepository.deleteIfMatches(emailHmac, codeHmac)).thenReturn(false);

        completeVerificationCodeLogin(EMAIL, VERIFICATION_CODE)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_CODE"))
                .andExpect(jsonPath("$.message").value("验证码无效或已过期"));

        verifyNoInteractions(accountService, refreshTokenRepository);
    }

    @Test
    public void completeVerificationCodeLogin_shouldRejectUnavailableAccount() throws Exception {
        byte[] emailHmac = emailCrypto.hmac(EMAIL);
        byte[] codeHmac = verificationCodeHmac.computeForLogin(emailHmac, VERIFICATION_CODE);
        when(verificationCodeLoginSessionRepository.deleteIfMatches(emailHmac, codeHmac)).thenReturn(true);
        when(accountService.requireActiveAccountByEmailHmac(emailHmac)).thenThrow(new AccountUnavailableException());

        completeVerificationCodeLogin(EMAIL, VERIFICATION_CODE)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value("当前账号不可用"));

        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    public void completeVerificationCodeLogin_shouldRejectInvalidRequestParameters() throws Exception {
        for (String invalidEmail : new String[]{NICKNAME, " "}) {
            completeVerificationCodeLogin(invalidEmail, VERIFICATION_CODE)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
        for (String invalidCode : new String[]{"12345", "1234567", "abcdef", " "}) {
            completeVerificationCodeLogin(EMAIL, invalidCode)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }

        verifyNoInteractions(verificationCodeLoginSessionRepository, accountService, refreshTokenRepository);
    }

    private void assertSignedTokens(MvcResult result, Role role) throws Exception {
        LoginResponse response = mapper.readValue(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8),
                LoginResponse.class
        );
        var accessJwt = accessDecoder.decode(response.accessToken());
        var refreshJwt = refreshDecoder.decode(response.refreshToken());
        assertEquals(Long.toString(ACCOUNT_ID), accessJwt.getSubject());
        assertEquals(Long.toString(ACCOUNT_ID), refreshJwt.getSubject());
        assertEquals(role.name(), accessJwt.getClaimAsString("role"));
        assertEquals(role.name(), refreshJwt.getClaimAsString("role"));

        var refreshTokenCaptor = ArgumentCaptor.forClass(RefreshTokenEntry.class);
        verify(refreshTokenRepository).save(refreshTokenCaptor.capture());
        RefreshTokenEntry savedToken = refreshTokenCaptor.getValue();
        assertEquals(ACCOUNT_ID, savedToken.getAccountId());
        assertEquals(jwtTokenService.hashRefreshToken(response.refreshToken()), savedToken.getRefreshTokenHash());
        assertEquals(refreshJwt.getExpiresAt(), savedToken.getExpiresAt());
    }

    private ResultActions login(String email) throws Exception {
        return mockMvc.perform(post(LOGIN_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("email", email, "password", PASSWORD))));
    }

    private ResultActions startVerificationCodeLogin(String email) throws Exception {
        return mockMvc.perform(post(START_VERIFICATION_CODE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("email", email))));
    }

    private ResultActions completeVerificationCodeLogin(String email, String verificationCode) throws Exception {
        return mockMvc.perform(post(COMPLETE_VERIFICATION_CODE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("email", email, "verificationCode", verificationCode))));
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
