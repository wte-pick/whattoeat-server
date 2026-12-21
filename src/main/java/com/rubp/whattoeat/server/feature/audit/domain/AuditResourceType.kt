package com.rubp.whattoeat.server.feature.audit.domain

import com.fasterxml.jackson.annotation.JsonProperty
import org.springframework.core.convert.converter.Converter
import org.springframework.stereotype.Component

enum class AuditResourceType {
    @JsonProperty("stall") STALL,
    @JsonProperty("stall_category") STALL_CATEGORY,
    @JsonProperty("dish") DISH,
    @JsonProperty("image") IMAGE,
    @JsonProperty("rating") RATING,
    @JsonProperty("account") ACCOUNT,
    @JsonProperty("invitation") INVITATION,
    @JsonProperty("campus") CAMPUS,
    @JsonProperty("building") BUILDING,
    @JsonProperty("location") LOCATION;

    @Component
    class AuditResourceTypeConverter : Converter<String, AuditResourceType> {

        override fun convert(source: String): AuditResourceType = when (source) {
            "stall" -> STALL
            "stall_category" -> STALL_CATEGORY
            "dish" -> DISH
            "image" -> IMAGE
            "rating" -> RATING
            "account" -> ACCOUNT
            "invitation" -> INVITATION
            "campus" -> CAMPUS
            "building" -> BUILDING
            "location" -> LOCATION
            else -> throw IllegalArgumentException("Invalid audit resource type: $source")
        }
    }
}
