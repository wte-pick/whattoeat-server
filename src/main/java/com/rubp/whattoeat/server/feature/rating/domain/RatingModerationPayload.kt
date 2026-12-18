package com.rubp.whattoeat.server.feature.rating.domain

import com.rubp.whattoeat.server.core.json.JsonStringId
import com.rubp.whattoeat.server.core.json.JsonStringIdList
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationPayload

data class RatingModerationPayload(
    @JsonStringId val stallId: Long,
    val score: Double,
    val comment: String?,
    val anonymous: Boolean,
    @JsonStringIdList val dishIds: List<Long>,
    val newDishes: List<String>
) : ModerationPayload
