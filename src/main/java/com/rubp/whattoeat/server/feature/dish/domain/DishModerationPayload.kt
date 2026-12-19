package com.rubp.whattoeat.server.feature.dish.domain

import com.rubp.whattoeat.server.core.json.JsonId
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationPayload

data class DishModerationPayload(
    val name: String,
    @JsonId val stallId: Long
) : ModerationPayload