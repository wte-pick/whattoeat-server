package com.rubp.whattoeat.server.feature.moderation.domain

import com.fasterxml.jackson.annotation.JsonProperty
import com.rubp.whattoeat.server.feature.audit.domain.AuditResourceType
import org.springframework.core.convert.converter.Converter
import org.springframework.stereotype.Component

enum class ModerationResourceType(
    val auditResourceType: AuditResourceType
) {
    @JsonProperty("dish") DISH(AuditResourceType.DISH),
    @JsonProperty("stall") STALL(AuditResourceType.STALL),
    @JsonProperty("rating") RATING(AuditResourceType.RATING);

    @Component
    class ModerationResourceTypeConverter : Converter<String, ModerationResourceType> {

        override fun convert(source: String): ModerationResourceType = when (source) {
            "dish" -> DISH
            "stall" -> STALL
            "rating" -> RATING
            else -> throw IllegalArgumentException("Invalid moderation resource type: $source")
        }
    }
}
