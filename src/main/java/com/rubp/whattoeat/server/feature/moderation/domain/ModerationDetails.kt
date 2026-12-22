package com.rubp.whattoeat.server.feature.moderation.domain

import com.rubp.whattoeat.server.core.json.JsonId
import tools.jackson.databind.JsonNode
import java.time.Instant

data class ModerationDetails(
    @JsonId val id: Long,
    val status: ModerationStatus,
    val operation: ModerationOperation,
    val resourceType: ModerationResourceType,
    @JsonId val resourceId: Long?,
    val payload: JsonNode,
    val rejectReason: String?,
    val createdAt: Instant,
    val moderatedAt: Instant?
)
