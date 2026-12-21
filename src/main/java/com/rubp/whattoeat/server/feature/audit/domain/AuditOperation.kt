package com.rubp.whattoeat.server.feature.audit.domain

import com.fasterxml.jackson.annotation.JsonProperty

enum class AuditOperation {
    @JsonProperty("create") CREATE,
    @JsonProperty("update") UPDATE,
    @JsonProperty("delete") DELETE,
    @JsonProperty("approve") APPROVE,
    @JsonProperty("reject") REJECT,
    @JsonProperty("ban") BAN
}
