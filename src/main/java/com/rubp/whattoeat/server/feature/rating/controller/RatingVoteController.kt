package com.rubp.whattoeat.server.feature.rating.controller

import com.rubp.whattoeat.server.feature.auth.domain.requireUserId
import com.rubp.whattoeat.server.feature.rating.model.RatingVoteRequest
import com.rubp.whattoeat.server.feature.rating.model.RatingVoteResponse
import com.rubp.whattoeat.server.feature.rating.service.RatingVoteService
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api")
class RatingVoteController(
    private val ratingVoteService: RatingVoteService
) {
    @PutMapping("/ratings/{ratingId}/vote")
    fun voteRating(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable("ratingId") ratingId: Long,
        @RequestBody request: RatingVoteRequest
    ): RatingVoteResponse {
        return ratingVoteService.voteRating(jwt.requireUserId(), ratingId, request.type)
    }

    @DeleteMapping("/ratings/{ratingId}/vote")
    fun removeVote(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable("ratingId") ratingId: Long
    ): RatingVoteResponse {
        return ratingVoteService.removeVote(jwt.requireUserId(), ratingId)
    }
}
