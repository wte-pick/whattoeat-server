package com.rubp.whattoeat.server.feature.dish.model

import com.rubp.whattoeat.server.core.json.JsonStringId

data class DishResponse(
    @JsonStringId val id: Long,
    val name: String,
    val averageScore: Double?,
    val ratingCount: Long
)
