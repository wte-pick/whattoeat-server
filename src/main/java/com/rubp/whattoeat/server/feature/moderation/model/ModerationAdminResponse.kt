package com.rubp.whattoeat.server.feature.moderation.model

import com.rubp.whattoeat.server.core.json.JsonStringId
import com.rubp.whattoeat.server.feature.account.model.AccountBrief
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationStatus
import tools.jackson.databind.JsonNode
import java.time.Instant

data class ModerationAdminResponse(
    @JsonStringId val id: Long,
    val status: ModerationStatus,
    val operation: ModerationOperation,
    val resourceType: ModerationResourceType,
    @JsonStringId val resourceId: Long?,
    val payload: JsonNode,
    val rejectReason: String?,
    val submitter: AccountBrief,
    val moderator: AccountBrief?,
    val createdAt: Instant,
    val moderatedAt: Instant?
)
