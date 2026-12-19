package com.rubp.whattoeat.server.feature.audit.model

import com.rubp.whattoeat.server.core.json.JsonId
import com.rubp.whattoeat.server.feature.account.model.AccountBrief
import com.rubp.whattoeat.server.feature.audit.domain.AuditOperation
import com.rubp.whattoeat.server.feature.audit.domain.AuditResourceType
import java.time.Instant

data class AdminAuditLogResponse(
    @JsonId val id: Long,
    val admin: AccountBrief,
    val operation: AuditOperation,
    val resourceType: AuditResourceType,
    @JsonId val resourceId: Long?,
    val summary: String,
    val createdAt: Instant
)
