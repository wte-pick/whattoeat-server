package com.rubp.whattoeat.server.feature.rating.model

import com.rubp.whattoeat.server.feature.rating.domain.RatingVoteType

data class RatingVoteRequest(
    val type: RatingVoteType
)
