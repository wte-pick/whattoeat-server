package com.rubp.whattoeat.server.feature.rating.controller

import com.rubp.whattoeat.server.feature.auth.domain.requireUserId
import com.rubp.whattoeat.server.feature.rating.model.SubmitRatingRequest
import com.rubp.whattoeat.server.feature.rating.model.SubmitRatingResponse
import com.rubp.whattoeat.server.feature.rating.service.RatingService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class RatingController(
    private val ratingService: RatingService
) {
    @PostMapping("/stalls/{stallId}/ratings")
    fun submitRating(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable("stallId") stallId: Long,
        @Valid @RequestBody request: SubmitRatingRequest
    ): ResponseEntity<SubmitRatingResponse> {
        val response = ratingService.submitRating(jwt.requireUserId(), stallId, request)
        val status = if (response.published) HttpStatus.CREATED else HttpStatus.ACCEPTED
        return ResponseEntity.status(status).body(response)
    }

    @DeleteMapping("/ratings/{ratingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteRating(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable("ratingId") ratingId: Long
    ) {
        ratingService.deleteRating(jwt.requireUserId(), ratingId)
    }
}
