package com.rubp.whattoeat.server.feature.dish.model

import com.rubp.whattoeat.server.core.json.JsonId

data class DishBrief(
    @JsonId val id: Long,
    val name: String
)
