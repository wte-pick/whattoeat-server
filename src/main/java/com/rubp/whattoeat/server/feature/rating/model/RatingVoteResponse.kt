package com.rubp.whattoeat.server.feature.rating.model

import com.rubp.whattoeat.server.feature.rating.domain.RatingVoteType

data class RatingVoteResponse(
    val myVote: RatingVoteType?,
    val helpfulCount: Long
)
