package com.rubp.whattoeat.server.feature.moderation.domain

import com.fasterxml.jackson.annotation.JsonProperty
import com.rubp.whattoeat.server.feature.audit.domain.AuditResourceType

enum class ModerationResourceType(
    val auditResourceType: AuditResourceType
) {
    @JsonProperty("dish") DISH(AuditResourceType.DISH),
    @JsonProperty("stall") STALL(AuditResourceType.STALL),
    @JsonProperty("rating") RATING(AuditResourceType.RATING)
}
