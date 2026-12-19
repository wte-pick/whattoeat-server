package com.rubp.whattoeat.server.feature.rating.model

import com.rubp.whattoeat.server.core.json.JsonId
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationDetails

data class SubmitRatingResponse(
    val published: Boolean,
    @JsonId val ratingId: Long?,
    val moderation: ModerationDetails?
)
