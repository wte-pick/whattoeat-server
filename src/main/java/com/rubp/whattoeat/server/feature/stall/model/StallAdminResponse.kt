package com.rubp.whattoeat.server.feature.stall.model

import com.rubp.whattoeat.server.core.json.JsonStringId

data class StallAdminResponse(
    @JsonStringId val id: Long,
    val slot: Int,
    val name: String,
    @JsonStringId val locationId: Long,
    val active: Boolean,
    val averageScore: Double?,
    val ratingCount: Long
)
