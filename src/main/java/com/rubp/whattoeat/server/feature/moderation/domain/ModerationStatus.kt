package com.rubp.whattoeat.server.feature.moderation.domain

import com.fasterxml.jackson.annotation.JsonProperty
import org.springframework.core.convert.converter.Converter
import org.springframework.stereotype.Component

enum class ModerationStatus {
    @JsonProperty("pending") PENDING,
    @JsonProperty("approved") APPROVED,
    @JsonProperty("rejected") REJECTED;

    @Component
    class ModerationStatusConverter : Converter<String, ModerationStatus> {

        override fun convert(source: String): ModerationStatus = when (source) {
            "pending" -> PENDING
            "approved" -> APPROVED
            "rejected" -> REJECTED
            else -> throw IllegalArgumentException("Invalid moderation status: $source")
        }
    }
}
