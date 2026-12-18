package com.rubp.whattoeat.server.feature.stall.domain

import com.rubp.whattoeat.server.core.json.JsonStringId
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationPayload

data class StallModerationPayload(
    val slot: Int,
    val name: String,
    @JsonStringId val locationId: Long
) : ModerationPayload
