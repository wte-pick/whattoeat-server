package com.rubp.whattoeat.server.feature.rating.controller

import com.rubp.whattoeat.server.core.model.CursorPageResponse
import com.rubp.whattoeat.server.feature.account.domain.Role
import com.rubp.whattoeat.server.feature.account.model.AccountBrief
import com.rubp.whattoeat.server.feature.auth.config.SecurityConfig
import com.rubp.whattoeat.server.feature.auth.domain.JwtTokenType
import com.rubp.whattoeat.server.feature.auth.service.JwtTokenService
import com.rubp.whattoeat.server.feature.dish.model.DishBrief
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationDetails
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationStatus
import com.rubp.whattoeat.server.feature.rating.domain.RatingModerationPayload
import com.rubp.whattoeat.server.feature.rating.domain.RatingSort
import com.rubp.whattoeat.server.feature.rating.domain.RatingVoteType
import com.rubp.whattoeat.server.feature.rating.exception.RatingCooldownException
import com.rubp.whattoeat.server.feature.rating.exception.RatingDishAlreadyExistsException
import com.rubp.whattoeat.server.feature.rating.exception.RatingDishUnavailableException
import com.rubp.whattoeat.server.feature.rating.exception.RatingForbiddenException
import com.rubp.whattoeat.server.feature.rating.exception.RatingNotFoundException
import com.rubp.whattoeat.server.feature.rating.model.RatingResponse
import com.rubp.whattoeat.server.feature.rating.model.SubmitRatingRequest
import com.rubp.whattoeat.server.feature.rating.model.SubmitRatingResponse
import com.rubp.whattoeat.server.feature.rating.service.RatingService
import com.rubp.whattoeat.server.testsupport.JwtTestKeys
import org.hamcrest.Matchers.nullValue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@WebMvcTest(controllers = [RatingController::class])
@ActiveProfiles("test")
@Import(JwtTokenService::class, SecurityConfig::class)
class RatingControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var jwtTokenService: JwtTokenService

    @Autowired
    private lateinit var jsonMapper: JsonMapper

    @MockitoBean
    private lateinit var ratingService: RatingService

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
    fun submitRating_shouldReturnCreatedWhenPublished() {
        val response = SubmitRatingResponse(published = true, ratingId = 60L, moderation = null)
        `when`(ratingService.submitRating(eq(123L), eq(12L), anyRequest())).thenReturn(response)

        performSubmit(
            123L,
            12L,
            """{"score": 4.5, "comment": "   ", "anonymous": true, "dishIds": [1, 2, 1]}"""
        )
            .andExpect(status().isCreated())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.published").value(true))
            .andExpect(jsonPath("$.ratingId").value(60))
            .andExpect(jsonPath("$.moderation").value(nullValue()))

        val requestCaptor = ArgumentCaptor.forClass(SubmitRatingRequest::class.java)
        verify(ratingService).submitRating(eq(123L), eq(12L), captureRequest(requestCaptor))
        val captured = requestCaptor.value
        assertEquals(4.5, captured.score)
        assertNull(captured.comment)
        assertTrue(captured.anonymous)
        assertEquals(listOf(1L, 2L), captured.dishIds)
    }

    @Test
    fun submitRating_shouldReturnAcceptedWhenQueuedForModeration() {
        val createdAt = Instant.parse("2026-11-30T04:00:00Z")
        val payloadNode = jsonMapper.valueToTree<JsonNode>(
            RatingModerationPayload(12L, 4.0, "好吃", false, emptyList(), listOf("水煮鱼"))
        )
        val moderation = ModerationDetails(
            id = 55L,
            status = ModerationStatus.PENDING,
            operation = ModerationOperation.CREATE,
            resourceType = ModerationResourceType.RATING,
            resourceId = null,
            payload = payloadNode,
            rejectReason = null,
            createdAt = createdAt,
            moderatedAt = null
        )
        `when`(ratingService.submitRating(eq(123L), eq(12L), anyRequest()))
            .thenReturn(SubmitRatingResponse(published = false, ratingId = null, moderation = moderation))

        performSubmit(
            123L,
            12L,
            """{"score": 4.0, "comment": " 好吃 ", "newDishes": ["  Banana ", "banana", "水煮鱼"]}"""
        )
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.published").value(false))
            .andExpect(jsonPath("$.ratingId").value(nullValue()))
            .andExpect(jsonPath("$.moderation.id").value(55))
            .andExpect(jsonPath("$.moderation.status").value("pending"))
            .andExpect(jsonPath("$.moderation.operation").value("create"))
            .andExpect(jsonPath("$.moderation.resourceType").value("rating"))

        val requestCaptor = ArgumentCaptor.forClass(SubmitRatingRequest::class.java)
        verify(ratingService).submitRating(eq(123L), eq(12L), captureRequest(requestCaptor))
        val captured = requestCaptor.value
        assertEquals("好吃", captured.comment)
        assertEquals(listOf("Banana", "水煮鱼"), captured.newDishes)
    }

    @Test
    fun submitRating_shouldRejectUnauthenticatedRequest() {
        mockMvc.perform(
            post("/api/stalls/{stallId}/ratings", 12L)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"score": 4.5}""")
        )
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_ACCESS_TOKEN"))

        verifyNoInteractions(ratingService)
    }

    @Test
    fun submitRating_shouldRejectInvalidRequestBody() {
        val cases = listOf(
            "{}" to "请求体格式无效",
            """{"score": 4.3}""" to "请求参数无效",
            """{"score": 4.0, "comment": "${"a".repeat(1001)}"}""" to "请求参数无效",
            """{"score": 4.0, "newDishes": ["   "]}""" to "请求参数无效",
            """{"score": 4.0, "newDishes": ["${"a".repeat(41)}"]}""" to "请求参数无效",
            """{"score": 4.0, "newDishes": ["${"中".repeat(21)}"]}""" to "请求参数无效",
            """{"score": 4.0, "newDishes": ["红烧\n肉"]}""" to "请求参数无效",
            """{"score": 4.0, "dishIds": [1,2,3,4,5,6,7,8,9], "newDishes": ["菜1","菜2"]}""" to "请求参数无效"
        )

        for ((body, expectedMessage) in cases) {
            performSubmit(123L, 12L, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.message").value(expectedMessage))
        }

        verifyNoInteractions(ratingService)
    }

    @Test
    fun submitRating_shouldMapRatingExceptions() {
        val cases = listOf(
            Triple(RatingCooldownException(), HttpStatus.TOO_MANY_REQUESTS, "RATING_COOLDOWN" to null),
            Triple(RatingDishUnavailableException(), HttpStatus.CONFLICT, "RATING_DISH_UNAVAILABLE" to null),
            Triple(
                RatingDishAlreadyExistsException(listOf("红烧肉", "水煮鱼")),
                HttpStatus.CONFLICT,
                "RATING_DISH_ALREADY_EXISTS" to "该档口下已存在以下菜品：红烧肉、水煮鱼"
            )
        )

        for ((exception, expectedStatus, codeAndMessage) in cases) {
            val (expectedCode, expectedMessage) = codeAndMessage
            `when`(ratingService.submitRating(eq(123L), eq(12L), anyRequest())).thenThrow(exception)

            val result = performSubmit(123L, 12L, """{"score": 4.0}""")
                .andExpect(status().`is`(expectedStatus.value()))
                .andExpect(jsonPath("$.code").value(expectedCode))
            if (expectedMessage != null) {
                result.andExpect(jsonPath("$.message").value(expectedMessage))
            }
        }
    }

    @Test
    fun deleteRating_shouldReturnNoContent() {
        val accessToken = jwtTokenService.createToken(123L, Role.USER, JwtTokenType.ACCESS)

        mockMvc.perform(
            delete("/api/ratings/{ratingId}", 60L)
                .header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
        )
            .andExpect(status().isNoContent())

        verify(ratingService).deleteRating(123L, 60L)
    }

    @Test
    fun deleteRating_shouldRejectUnauthenticatedRequest() {
        mockMvc.perform(delete("/api/ratings/{ratingId}", 60L))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_ACCESS_TOKEN"))

        verifyNoInteractions(ratingService)
    }

    @Test
    fun deleteRating_shouldMapDeleteExceptions() {
        val accessToken = jwtTokenService.createToken(123L, Role.USER, JwtTokenType.ACCESS)
        val cases = listOf(
            Triple(RatingNotFoundException(), HttpStatus.NOT_FOUND, "RATING_NOT_FOUND" to "评价不存在"),
            Triple(RatingForbiddenException(), HttpStatus.FORBIDDEN, "RATING_FORBIDDEN" to "无权删除他人的评价")
        )

        for ((exception, expectedStatus, codeAndMessage) in cases) {
            val (expectedCode, expectedMessage) = codeAndMessage
            doThrow(exception).`when`(ratingService).deleteRating(123L, 60L)

            mockMvc.perform(
                delete("/api/ratings/{ratingId}", 60L)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
            )
                .andExpect(status().`is`(expectedStatus.value()))
                .andExpect(jsonPath("$.code").value(expectedCode))
                .andExpect(jsonPath("$.message").value(expectedMessage))
        }
    }

    @Test
    fun listRatings_shouldReturnPublicListAndSupportOptionalAuthAndSort() {
        val createdAt = Instant.parse("2026-12-07T10:00:00Z")
        `when`(ratingService.listRatings(null, 12L, RatingSort.LATEST, null, 20)).thenReturn(
            CursorPageResponse(
                items = listOf(
                    RatingResponse(60L, 4.5, "好吃", null, false, listOf(DishBrief(40L, "红烧肉")), 5L, null, createdAt),
                    RatingResponse(61L, 3.0, null, AccountBrief(10L, "张三"), false, emptyList(), 1L, null, createdAt)
                ),
                endCursor = "cursor-1", hasMore = true
            )
        )
        mockMvc.perform(get("/api/stalls/{stallId}/ratings", 12L))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(2))
            .andExpect(jsonPath("$.items[0].anonymous").doesNotExist())
            .andExpect(jsonPath("$.items[0].commenter").value(nullValue()))
            .andExpect(jsonPath("$.items[0].mine").value(false))
            .andExpect(jsonPath("$.items[0].dishes[0].id").value(40))
            .andExpect(jsonPath("$.items[0].dishes[0].name").value("红烧肉"))
            .andExpect(jsonPath("$.items[0].helpfulCount").value(5))
            .andExpect(jsonPath("$.items[0].myVote").value(nullValue()))
            .andExpect(jsonPath("$.items[0].unhelpfulCount").doesNotExist())
            .andExpect(jsonPath("$.items[0].hotScore").doesNotExist())
            .andExpect(jsonPath("$.items[1].commenter.id").value(10))
            .andExpect(jsonPath("$.items[1].commenter.name").value("张三"))
            .andExpect(jsonPath("$.endCursor").value("cursor-1"))
            .andExpect(jsonPath("$.hasMore").value(true))

        val token = jwtTokenService.createToken(123L, Role.USER, JwtTokenType.ACCESS)
        `when`(ratingService.listRatings(123L, 12L, RatingSort.HOT, "cursor-1", 10)).thenReturn(
            CursorPageResponse(
                items = listOf(RatingResponse(60L, 4.5, "好吃", null, true, emptyList(), 5L, RatingVoteType.HELPFUL, createdAt)),
                endCursor = "cursor-2", hasMore = false
            )
        )
        mockMvc.perform(
            get("/api/stalls/{stallId}/ratings", 12L).param("sort", "hot").param("after", "cursor-1").param("size", "10")
                .header(HttpHeaders.AUTHORIZATION, "Bearer $token")
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].mine").value(true))
            .andExpect(jsonPath("$.items[0].myVote").value("helpful"))
            .andExpect(jsonPath("$.endCursor").value("cursor-2"))
            .andExpect(jsonPath("$.hasMore").value(false))
        verify(ratingService).listRatings(123L, 12L, RatingSort.HOT, "cursor-1", 10)
    }

    @Test
    fun listRatings_shouldBindLowercaseSortParams() {
        for ((paramValue, expectedSort) in listOf("latest" to RatingSort.LATEST, "oldest" to RatingSort.OLDEST)) {
            `when`(ratingService.listRatings(null, 12L, expectedSort, null, 20))
                .thenReturn(CursorPageResponse(items = emptyList(), endCursor = null, hasMore = false))

            mockMvc.perform(get("/api/stalls/{stallId}/ratings", 12L).param("sort", paramValue))
                .andExpect(status().isOk())

            verify(ratingService).listRatings(null, 12L, expectedSort, null, 20)
        }
    }

    @Test
    fun listRatings_shouldRejectInvalidQueryParams() {
        for ((param, value) in listOf("sort" to "INVALID", "size" to "0", "size" to "101")) {
            mockMvc.perform(get("/api/stalls/{stallId}/ratings", 12L).param(param, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
        }

        verifyNoInteractions(ratingService)
    }

    private fun performSubmit(userId: Long, stallId: Long, body: String): ResultActions {
        val accessToken = jwtTokenService.createToken(userId, Role.USER, JwtTokenType.ACCESS)
        return mockMvc.perform(
            post("/api/stalls/{stallId}/ratings", stallId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
        )
    }

    private fun anyRequest(): SubmitRatingRequest {
        any(SubmitRatingRequest::class.java)
        return SubmitRatingRequest(score = 0.0)
    }

    private fun captureRequest(captor: ArgumentCaptor<SubmitRatingRequest>): SubmitRatingRequest {
        captor.capture()
        return SubmitRatingRequest(score = 0.0)
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    class TestConfig {
        @Bean
        fun clock(): Clock = Clock.fixed(Instant.now(), ZoneOffset.UTC)
    }
}
