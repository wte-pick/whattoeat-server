package com.rubp.whattoeat.server.feature.moderation.domain

import com.rubp.whattoeat.server.core.json.JsonStringId
import tools.jackson.databind.JsonNode
import java.time.Instant

data class ModerationDetails(
    @JsonStringId val id: Long,
    val status: ModerationStatus,
    val operation: ModerationOperation,
    val resourceType: ModerationResourceType,
    @JsonStringId val resourceId: Long?,
    val payload: JsonNode,
    val rejectReason: String?,
    val createdAt: Instant,
    val moderatedAt: Instant?
)
