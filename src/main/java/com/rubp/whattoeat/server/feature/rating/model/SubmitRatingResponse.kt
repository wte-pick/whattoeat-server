package com.rubp.whattoeat.server.feature.rating.model

import com.rubp.whattoeat.server.core.json.JsonStringId
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationDetails

data class SubmitRatingResponse(
    val published: Boolean,
    @JsonStringId val ratingId: Long?,
    val moderation: ModerationDetails?
)
