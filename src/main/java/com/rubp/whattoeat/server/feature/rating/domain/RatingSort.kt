package com.rubp.whattoeat.server.feature.rating.domain

import com.fasterxml.jackson.annotation.JsonProperty
import org.springframework.core.convert.converter.Converter
import org.springframework.stereotype.Component

enum class RatingSort {
    @JsonProperty("latest") LATEST,
    @JsonProperty("oldest") OLDEST,
    @JsonProperty("hot") HOT;

    @Component
    class RatingSortConverter: Converter<String, RatingSort> {

        override fun convert(source: String): RatingSort = when (source) {
            "latest" -> LATEST
            "oldest" -> OLDEST
            "hot" -> HOT
            else -> throw IllegalArgumentException("Invalid rating sort: $source")
        }
    }
}
