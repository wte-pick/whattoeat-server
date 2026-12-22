package com.rubp.whattoeat.server.feature.rating.controller

import com.rubp.whattoeat.server.feature.account.domain.Role
import com.rubp.whattoeat.server.feature.auth.config.SecurityConfig
import com.rubp.whattoeat.server.feature.auth.domain.JwtTokenType
import com.rubp.whattoeat.server.feature.auth.service.JwtTokenService
import com.rubp.whattoeat.server.feature.rating.exception.RatingNotFoundException
import com.rubp.whattoeat.server.feature.rating.service.RatingAdminService
import com.rubp.whattoeat.server.testsupport.JwtTestKeys
import org.junit.jupiter.api.Test
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@WebMvcTest(controllers = [RatingAdminController::class])
@ActiveProfiles("test")
@Import(JwtTokenService::class, SecurityConfig::class)
class RatingAdminControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var jwtTokenService: JwtTokenService

    @MockitoBean
    private lateinit var ratingAdminService: RatingAdminService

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
    fun deleteRating_shouldReturnNoContentForAdmin() {
        performDelete(Role.ADMIN, 60L)
            .andExpect(status().isNoContent())

        verify(ratingAdminService).deleteRating(60L)
    }

    @Test
    fun deleteRating_shouldRejectNonAdminUser() {
        performDelete(Role.USER, 60L)
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))

        verifyNoInteractions(ratingAdminService)
    }

    @Test
    fun deleteRating_shouldReturnNotFoundWhenMissing() {
        doThrow(RatingNotFoundException()).`when`(ratingAdminService).deleteRating(60L)

        performDelete(Role.ADMIN, 60L)
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RATING_NOT_FOUND"))
    }

    private fun performDelete(role: Role, ratingId: Long): ResultActions {
        val accessToken = jwtTokenService.createToken(1L, role, JwtTokenType.ACCESS)
        return mockMvc.perform(
            delete("/api/admin/ratings/{ratingId}", ratingId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
        )
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    class TestConfig {
        @Bean
        fun clock(): Clock = Clock.fixed(Instant.now(), ZoneOffset.UTC)
    }
}
