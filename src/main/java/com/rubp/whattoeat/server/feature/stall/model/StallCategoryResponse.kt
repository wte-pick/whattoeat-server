package com.rubp.whattoeat.server.feature.stall.model

import com.rubp.whattoeat.server.core.json.JsonStringId

data class StallCategoryResponse(
    @JsonStringId val id: Long,
    val name: String
)
