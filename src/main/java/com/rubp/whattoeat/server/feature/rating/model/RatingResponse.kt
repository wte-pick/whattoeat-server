package com.rubp.whattoeat.server.feature.rating.model

import com.rubp.whattoeat.server.core.json.JsonId
import com.rubp.whattoeat.server.feature.account.model.AccountBrief
import com.rubp.whattoeat.server.feature.dish.model.DishBrief
import com.rubp.whattoeat.server.feature.rating.domain.RatingVoteType
import java.time.Instant

data class RatingResponse(
    @JsonId val id: Long,
    val score: Double,
    val comment: String?,
    val commenter: AccountBrief?,
    val mine: Boolean,
    val dishes: List<DishBrief>,
    val helpfulCount: Long,
    val myVote: RatingVoteType?,
    val createdAt: Instant
)
