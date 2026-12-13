package com.rubp.whattoeat.server.core.model

data class ResourceRatingSummary(
    val resourceId: Long,
    val averageScore: Double?,
    val ratingCount: Long
)
