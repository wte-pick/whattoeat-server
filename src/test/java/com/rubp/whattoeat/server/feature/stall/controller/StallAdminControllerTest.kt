package com.rubp.whattoeat.server.feature.stall.controller

import com.rubp.whattoeat.server.feature.account.domain.Role
import com.rubp.whattoeat.server.feature.auth.config.SecurityConfig
import com.rubp.whattoeat.server.feature.auth.domain.JwtTokenType
import com.rubp.whattoeat.server.feature.auth.service.JwtTokenService
import com.rubp.whattoeat.server.feature.stall.service.StallAdminService
import com.rubp.whattoeat.server.testsupport.JwtTestKeys
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.handler
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.Clock

@WebMvcTest(controllers = [StallAdminController::class])
@ActiveProfiles("test")
@Import(JwtTokenService::class, SecurityConfig::class)
class StallAdminControllerTest {
    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var jwtTokenService: JwtTokenService

    @MockitoBean
    private lateinit var stallAdminService: StallAdminService

    @Test
    fun renameStall_shouldOnlyRequireName() {
        perform(put("/api/admin/stalls/50/name"), """{"name":"面馆"}""")
            .andExpect(handler().methodName("renameStall"))
            .andExpect(status().isNoContent())

        perform(put("/api/admin/stalls/50/name"), """{"name":"  "}""")
            .andExpect(status().isBadRequest())
    }

    private fun perform(request: MockHttpServletRequestBuilder, body: String) = mockMvc.perform(
        request.header(
            HttpHeaders.AUTHORIZATION,
            "Bearer " + jwtTokenService.createToken(1L, Role.ADMIN, JwtTokenType.ACCESS)
        ).contentType(MediaType.APPLICATION_JSON).content(body)
    )

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    class TestConfig {
        @Bean
        fun clock(): Clock = Clock.systemUTC()
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun jwtProperties(registry: DynamicPropertyRegistry) {
            val keys = JwtTestKeys.generatePemKeyPair()
            registry.add("jwt.private-key-location", keys::privateKey)
            registry.add("jwt.public-key-location", keys::publicKey)
        }
    }
}
