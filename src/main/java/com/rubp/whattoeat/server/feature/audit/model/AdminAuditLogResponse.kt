package com.rubp.whattoeat.server.feature.audit.model

import com.rubp.whattoeat.server.core.json.JsonStringId
import com.rubp.whattoeat.server.feature.audit.domain.AuditOperation
import com.rubp.whattoeat.server.feature.audit.domain.AuditResourceType
import java.time.Instant

data class AdminAuditLogResponse(
    @JsonStringId val id: Long,
    @JsonStringId val adminId: Long,
    val adminName: String?,
    val operation: AuditOperation,
    val resourceType: AuditResourceType,
    @JsonStringId val resourceId: Long?,
    val summary: String,
    val createdAt: Instant
)
