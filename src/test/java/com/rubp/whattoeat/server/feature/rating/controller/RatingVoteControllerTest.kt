package com.rubp.whattoeat.server.feature.rating.controller

import com.rubp.whattoeat.server.feature.account.domain.Role
import com.rubp.whattoeat.server.feature.auth.config.SecurityConfig
import com.rubp.whattoeat.server.feature.auth.domain.JwtTokenType
import com.rubp.whattoeat.server.feature.auth.service.JwtTokenService
import com.rubp.whattoeat.server.feature.rating.domain.RatingVoteType
import com.rubp.whattoeat.server.feature.rating.exception.RatingNotFoundException
import com.rubp.whattoeat.server.feature.rating.model.RatingVoteResponse
import com.rubp.whattoeat.server.feature.rating.service.RatingVoteService
import com.rubp.whattoeat.server.testsupport.JwtTestKeys
import org.hamcrest.Matchers.nullValue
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
import org.springframework.http.MediaType
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@WebMvcTest(controllers = [RatingVoteController::class])
@ActiveProfiles("test")
@Import(JwtTokenService::class, SecurityConfig::class)
class RatingVoteControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var jwtTokenService: JwtTokenService

    @MockitoBean
    private lateinit var ratingVoteService: RatingVoteService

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
    fun voteRating_shouldReturnOkWithVoteSummary() {
        `when`(ratingVoteService.voteRating(123L, 60L, RatingVoteType.UNHELPFUL))
            .thenReturn(RatingVoteResponse(myVote = RatingVoteType.UNHELPFUL, helpfulCount = 12L))

        performVote(123L, 60L, """{"type": "UNHELPFUL"}""")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.myVote").value("UNHELPFUL"))
            .andExpect(jsonPath("$.helpfulCount").value(12))
            .andExpect(jsonPath("$.unhelpfulCount").doesNotExist())

        verify(ratingVoteService).voteRating(123L, 60L, RatingVoteType.UNHELPFUL)
    }

    @Test
    fun removeVote_shouldReturnOkWithClearedVote() {
        `when`(ratingVoteService.removeVote(123L, 60L))
            .thenReturn(RatingVoteResponse(myVote = null, helpfulCount = 11L))

        val accessToken = jwtTokenService.createToken(123L, Role.USER, JwtTokenType.ACCESS)
        mockMvc.perform(
            delete("/api/ratings/{ratingId}/vote", 60L)
                .header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.myVote").value(nullValue()))
            .andExpect(jsonPath("$.helpfulCount").value(11))

        verify(ratingVoteService).removeVote(123L, 60L)
    }

    @Test
    fun voteEndpoints_shouldRejectUnauthenticatedRequest() {
        mockMvc.perform(
            put("/api/ratings/{ratingId}/vote", 60L)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"type": "HELPFUL"}""")
        )
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_ACCESS_TOKEN"))

        mockMvc.perform(delete("/api/ratings/{ratingId}/vote", 60L))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_ACCESS_TOKEN"))

        verifyNoInteractions(ratingVoteService)
    }

    @Test
    fun voteRating_shouldRejectInvalidRequestBody() {
        for (body in listOf("{}", """{"type": null}""", """{"type": "INVALID"}""", """{"type": 0}""")) {
            performVote(123L, 60L, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
        }

        verifyNoInteractions(ratingVoteService)
    }

    @Test
    fun voteRating_shouldReturnNotFoundWhenMissing() {
        `when`(ratingVoteService.voteRating(123L, 60L, RatingVoteType.HELPFUL))
            .thenThrow(RatingNotFoundException())

        performVote(123L, 60L, """{"type": "HELPFUL"}""")
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("RATING_NOT_FOUND"))
    }

    private fun performVote(userId: Long, ratingId: Long, body: String): ResultActions {
        val accessToken = jwtTokenService.createToken(userId, Role.USER, JwtTokenType.ACCESS)
        return mockMvc.perform(
            put("/api/ratings/{ratingId}/vote", ratingId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
        )
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    class TestConfig {
        @Bean
        fun clock(): Clock = Clock.fixed(Instant.now(), ZoneOffset.UTC)
    }
}
