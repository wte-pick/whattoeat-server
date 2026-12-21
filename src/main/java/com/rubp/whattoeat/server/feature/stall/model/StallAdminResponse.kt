package com.rubp.whattoeat.server.feature.stall.model

import com.rubp.whattoeat.server.core.json.JsonId

data class StallAdminResponse(
    @JsonId val id: Long,
    val slots: List<Int>,
    val name: String,
    @JsonId val locationId: Long,
    val active: Boolean,
    val averageScore: Double?,
    val ratingCount: Long
)
