package com.rubp.whattoeat.server.feature.audit.domain

import com.fasterxml.jackson.annotation.JsonProperty
import org.springframework.core.convert.converter.Converter
import org.springframework.stereotype.Component

enum class AuditOperation {
    @JsonProperty("create") CREATE,
    @JsonProperty("update") UPDATE,
    @JsonProperty("delete") DELETE,
    @JsonProperty("approve") APPROVE,
    @JsonProperty("reject") REJECT,
    @JsonProperty("ban") BAN;

    @Component
    class AuditOperationConverter : Converter<String, AuditOperation> {

        override fun convert(source: String): AuditOperation = when (source) {
            "create" -> CREATE
            "update" -> UPDATE
            "delete" -> DELETE
            "approve" -> APPROVE
            "reject" -> REJECT
            "ban" -> BAN
            else -> throw IllegalArgumentException("Invalid audit operation: $source")
        }
    }
}
