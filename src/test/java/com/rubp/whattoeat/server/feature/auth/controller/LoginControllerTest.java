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
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
    private static final String EMAIL = "user@example.com";
    private static final String USERNAME = "user";
    private static final String PASSWORD = "password";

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

        verify(accountService).verifyCredentials(EMAIL, PASSWORD);
    }

    @Test
    public void login_shouldRejectUsername() throws Exception {
        login(USERNAME)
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

    private ResultActions login(String email) throws Exception {
        return mockMvc.perform(post(LOGIN_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("email", email, "password", PASSWORD))));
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
