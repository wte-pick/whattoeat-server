package com.rubp.whattoeat.server.feature.moderation.domain

import com.fasterxml.jackson.annotation.JsonProperty

enum class ModerationOperation {
    @JsonProperty("create") CREATE,
    @JsonProperty("update") UPDATE
}
