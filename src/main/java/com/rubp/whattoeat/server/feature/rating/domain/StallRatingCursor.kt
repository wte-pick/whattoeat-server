package com.rubp.whattoeat.server.feature.rating.domain

import java.time.Instant

sealed interface StallRatingCursor {
    data class ByTime(val createdAt: Instant, val id: Long): StallRatingCursor

    data class ByHotness(
        val hotScore: Double,
        val helpfulCount: Long,
        val createdAt: Instant,
        val id: Long
    ): StallRatingCursor
}
