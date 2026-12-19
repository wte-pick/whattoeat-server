package com.rubp.whattoeat.server.feature.rating.domain

import com.rubp.whattoeat.server.core.json.JsonId
import com.rubp.whattoeat.server.core.json.JsonIdCollection
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationPayload

data class RatingModerationPayload(
    @JsonId val stallId: Long,
    val score: Double,
    val comment: String?,
    val anonymous: Boolean,
    @JsonIdCollection val dishIds: List<Long>,
    val newDishes: List<String>
) : ModerationPayload
