package com.rubp.whattoeat.server.feature.stall.domain

import com.rubp.whattoeat.server.core.json.JsonId
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationPayload

data class StallModerationPayload(
    val slot: Int,
    val name: String,
    @JsonId val locationId: Long
) : ModerationPayload
