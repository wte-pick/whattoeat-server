package com.rubp.whattoeat.server.feature.dish.model

import com.rubp.whattoeat.server.core.json.JsonId

data class DishResponse(
    @JsonId val id: Long,
    val name: String,
    val averageScore: Double?,
    val ratingCount: Long
)
