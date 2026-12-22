package com.rubp.whattoeat.server.feature.rating.domain

import com.fasterxml.jackson.annotation.JsonProperty

enum class RatingVoteType {
    @JsonProperty("helpful") HELPFUL,
    @JsonProperty("unhelpful") UNHELPFUL
}
