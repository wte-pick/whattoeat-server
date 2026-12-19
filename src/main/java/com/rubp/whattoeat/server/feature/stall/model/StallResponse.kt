package com.rubp.whattoeat.server.feature.stall.model

import com.rubp.whattoeat.server.core.json.JsonId

data class StallResponse(
    @JsonId val id: Long,
    val slot: Int,
    val name: String,
    @JsonId val locationId: Long,
    val averageScore: Double?,
    val ratingCount: Long
)
