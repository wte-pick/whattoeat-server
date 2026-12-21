package com.rubp.whattoeat.server.feature.moderation.domain

import com.fasterxml.jackson.annotation.JsonProperty

enum class ModerationStatus {
    @JsonProperty("pending") PENDING,
    @JsonProperty("approved") APPROVED,
    @JsonProperty("rejected") REJECTED
}
