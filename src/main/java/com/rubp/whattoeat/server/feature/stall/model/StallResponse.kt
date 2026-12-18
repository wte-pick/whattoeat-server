package com.rubp.whattoeat.server.feature.stall.model

import com.rubp.whattoeat.server.core.json.JsonStringId

data class StallResponse(
    @JsonStringId val id: Long,
    val slot: Int,
    val name: String,
    @JsonStringId val locationId: Long,
    val averageScore: Double?,
    val ratingCount: Long
)
