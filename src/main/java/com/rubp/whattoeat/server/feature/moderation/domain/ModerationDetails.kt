package com.rubp.whattoeat.server.feature.moderation.domain

import tools.jackson.databind.JsonNode
import java.time.Instant

data class ModerationDetails(
    val id: Long,
    val status: ModerationStatus,
    val operation: ModerationOperation,
    val resourceType: ModerationResourceType,
    val resourceId: Long?,
    val payload: JsonNode,
    val rejectReason: String?,
    val createdAt: Instant,
    val moderatedAt: Instant?
)
