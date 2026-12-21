package com.rubp.whattoeat.server.feature.rating.domain

import com.fasterxml.jackson.annotation.JsonProperty

enum class RatingSort {
    @JsonProperty("latest") LATEST,
    @JsonProperty("oldest") OLDEST,
    @JsonProperty("hot") HOT
}
