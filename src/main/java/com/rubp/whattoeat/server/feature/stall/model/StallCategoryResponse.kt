package com.rubp.whattoeat.server.feature.stall.model

import com.rubp.whattoeat.server.core.json.JsonId

data class StallCategoryResponse(
    @JsonId val id: Long,
    val name: String
)
