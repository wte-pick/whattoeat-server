package com.rubp.whattoeat.server.feature.auth.controller;

import com.rubp.whattoeat.server.core.config.PasswordConfig;
import com.rubp.whattoeat.server.feature.account.data.AccountEntry;
import com.rubp.whattoeat.server.feature.account.data.AccountRepository;
import com.rubp.whattoeat.server.feature.account.domain.AccountStatus;
import com.rubp.whattoeat.server.feature.account.domain.EmailCrypto;
import com.rubp.whattoeat.server.feature.account.domain.Role;
import com.rubp.whattoeat.server.feature.account.service.AccountService;
import com.rubp.whattoeat.server.feature.auth.config.SecurityConfig;
import com.rubp.whattoeat.server.feature.auth.data.RefreshTokenEntry;
import com.rubp.whattoeat.server.feature.auth.data.RefreshTokenRepository;
import com.rubp.whattoeat.server.feature.auth.model.LoginResponse;
import com.rubp.whattoeat.server.feature.auth.service.JwtTokenService;
import com.rubp.whattoeat.server.feature.auth.service.LoginService;
import com.rubp.whattoeat.server.feature.auth.service.SessionTokenService;
import com.rubp.whattoeat.server.testsupport.JwtTestKeys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = LoginController.class)
@ActiveProfiles("test")
@Import({
    LoginService.class,
    AccountService.class,
    JwtTokenService.class,
    SessionTokenService.class,
    PasswordConfig.class,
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
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenService jwtTokenService;

    @Autowired
    private Clock clock;

    @Autowired
    @Qualifier("jwtAccessDecoder")
    private JwtDecoder accessDecoder;

    @Autowired
    @Qualifier("jwtRefreshDecoder")
    private JwtDecoder refreshDecoder;

    @MockitoBean
    private AccountRepository accountRepository;

    @MockitoBean
    private EmailCrypto emailCrypto;

    @MockitoBean
    private RefreshTokenRepository refreshTokenRepository;

    @DynamicPropertySource
    static void jwtProperties(DynamicPropertyRegistry registry) throws Exception {
        JwtTestKeys keys = JwtTestKeys.generatePemKeyPair();
        registry.add("jwt.private-key-location", keys::privateKey);
        registry.add("jwt.public-key-location", keys::publicKey);
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    public void login_shouldReturnSignedTokensUsingEmail(Role role) throws Exception {
        AccountEntry account = givenActiveAccount(role);

        var result = login(EMAIL, PASSWORD)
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

        verify(emailCrypto).hmac(EMAIL);
        verify(accountRepository).findByEmailHmac(account.getEmailHmac());
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    public void login_shouldRejectUsername() throws Exception {
        login(USERNAME, PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        verifyNoInteractions(emailCrypto, accountRepository, refreshTokenRepository);
    }

    @Test
    public void login_shouldRejectLegacyIdentifierField() throws Exception {
        mockMvc.perform(post(LOGIN_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("identifier", EMAIL, "password", PASSWORD))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        verifyNoInteractions(emailCrypto, accountRepository, refreshTokenRepository);
    }

    @Test
    public void login_shouldRejectUnknownEmail() throws Exception {
        byte[] emailHmac = new byte[32];
        when(emailCrypto.hmac(EMAIL)).thenReturn(emailHmac);
        when(accountRepository.findByEmailHmac(emailHmac)).thenReturn(Optional.empty());

        assertInvalidCredentials(EMAIL, PASSWORD);

        verify(accountRepository).findByEmailHmac(emailHmac);
        verifyNoInteractions(refreshTokenRepository);
    }

    @Test
    public void login_shouldRejectIncorrectPassword() throws Exception {
        AccountEntry account = givenActiveAccount(Role.USER);

        assertInvalidCredentials(EMAIL, "wrong-password");

        verify(accountRepository).findByEmailHmac(account.getEmailHmac());
        verifyNoInteractions(refreshTokenRepository);
    }

    @ParameterizedTest
    @CsvSource({PASSWORD + ", ACCOUNT_UNAVAILABLE", "wrong-password, INVALID_CREDENTIALS"})
    public void login_shouldCheckPasswordBeforeAccountStatus(String password, String expectedCode) throws Exception {
        givenActiveAccount(Role.USER).disable();

        login(EMAIL, password)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(expectedCode));

        verifyNoInteractions(refreshTokenRepository);
    }

    private AccountEntry givenActiveAccount(Role role) {
        AccountEntry account = new AccountEntry(
                USERNAME, passwordEncoder.encode(PASSWORD), new byte[32], new byte[32],
                role, AccountStatus.ACTIVE, Instant.now(clock)
        );
        ReflectionTestUtils.setField(account, "id", ACCOUNT_ID);
        when(emailCrypto.hmac(EMAIL)).thenReturn(account.getEmailHmac());
        when(accountRepository.findByEmailHmac(account.getEmailHmac())).thenReturn(Optional.of(account));
        return account;
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post(LOGIN_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("email", email, "password", password))));
    }

    private void assertInvalidCredentials(String email, String password) throws Exception {
        login(email, password)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("邮箱或密码错误"));
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    static class TestConfig {

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.now(), ZoneOffset.UTC);
        }
    }
}
