package com.rubp.whattoeat.server.feature.moderation.controller

import com.rubp.whattoeat.server.core.model.PageResponse
import com.rubp.whattoeat.server.feature.account.domain.Role
import com.rubp.whattoeat.server.feature.account.model.AccountBrief
import com.rubp.whattoeat.server.feature.auth.config.SecurityConfig
import com.rubp.whattoeat.server.feature.auth.domain.JwtTokenType
import com.rubp.whattoeat.server.feature.auth.service.JwtTokenService
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationStatus
import com.rubp.whattoeat.server.feature.moderation.model.ModerationAdminResponse
import com.rubp.whattoeat.server.feature.moderation.service.ModerationAdminService
import com.rubp.whattoeat.server.testsupport.JwtTestKeys
import org.junit.jupiter.api.Test
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@WebMvcTest(controllers = [ModerationAdminController::class])
@ActiveProfiles("test")
@Import(JwtTokenService::class, SecurityConfig::class)
class ModerationAdminControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var jwtTokenService: JwtTokenService

    @Autowired
    private lateinit var jsonMapper: JsonMapper

    @MockitoBean
    private lateinit var moderationAdminService: ModerationAdminService

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun jwtProperties(registry: DynamicPropertyRegistry) {
            val keys = JwtTestKeys.generatePemKeyPair()
            registry.add("jwt.private-key-location", keys::privateKey)
            registry.add("jwt.public-key-location", keys::publicKey)
        }
    }

    @Test
    fun listModerations_shouldForwardLowercaseEnumParamsAndSerializeResponseForAdmin() {
        val createdAt = Instant.parse("2026-12-21T10:00:00Z")
        val item = ModerationAdminResponse(
            id = 55L,
            status = ModerationStatus.APPROVED,
            operation = ModerationOperation.CREATE,
            resourceType = ModerationResourceType.STALL,
            resourceId = 12L,
            payload = jsonMapper.createObjectNode(),
            rejectReason = null,
            submitter = AccountBrief(7L, "user"),
            moderator = AccountBrief(1L, "admin"),
            createdAt = createdAt,
            moderatedAt = createdAt
        )
        `when`(moderationAdminService.listModerations(ModerationStatus.APPROVED, ModerationResourceType.STALL, 1, 50))
            .thenReturn(PageResponse(listOf(item), 1, 50, 1L))

        performList(
            Role.ADMIN,
            get("/api/admin/moderations")
                .param("status", "approved")
                .param("resourceType", "stall")
                .param("page", "1")
                .param("size", "50")
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].status").value("approved"))
            .andExpect(jsonPath("$.items[0].operation").value("create"))
            .andExpect(jsonPath("$.items[0].resourceType").value("stall"))

        verify(moderationAdminService).listModerations(ModerationStatus.APPROVED, ModerationResourceType.STALL, 1, 50)
    }

    @Test
    fun listModerations_shouldRejectInvalidEnumParams() {
        performList(Role.ADMIN, get("/api/admin/moderations").param("status", "INVALID"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))

        performList(Role.ADMIN, get("/api/admin/moderations").param("resourceType", "INVALID"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))

        verifyNoInteractions(moderationAdminService)
    }

    @Test
    fun listModerations_shouldRejectRegularUser() {
        performList(Role.USER, get("/api/admin/moderations"))
            .andExpect(status().isForbidden())

        verifyNoInteractions(moderationAdminService)
    }

    private fun performList(role: Role, requestBuilder: MockHttpServletRequestBuilder): ResultActions {
        val accessToken = jwtTokenService.createToken(123L, role, JwtTokenType.ACCESS)
        return mockMvc.perform(requestBuilder.header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken"))
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    class TestConfig {
        @Bean
        fun clock(): Clock = Clock.fixed(Instant.now(), ZoneOffset.UTC)
    }
}
