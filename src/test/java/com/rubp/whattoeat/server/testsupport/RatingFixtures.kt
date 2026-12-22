package com.rubp.whattoeat.server.testsupport

import com.rubp.whattoeat.server.feature.rating.data.DishRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingVoteEntry
import com.rubp.whattoeat.server.feature.rating.domain.RatingVoteType
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import java.time.Instant

fun TestEntityManager.persistStallRating(
    stallId: Long,
    commenterId: Long,
    score: Double = 4.5,
    comment: String? = null,
    anonymous: Boolean = false,
    createdAt: Instant = Instant.parse("2026-01-01T00:00:00Z")
): Long {
    val entry = persistAndFlush(
        StallRatingEntry(
            stallId = stallId,
            commenterId = commenterId,
            score = score,
            comment = comment,
            anonymous = anonymous,
            createdAt = createdAt
        )
    )
    return entry.id
}

fun TestEntityManager.persistDishRating(
    stallRatingId: Long,
    dishId: Long
): Long {
    val stallRating = requireNotNull(find(StallRatingEntry::class.java, stallRatingId))
    val entry = persistAndFlush(
        DishRatingEntry(
            stallRating = stallRating,
            dishId = dishId
        )
    )
    return entry.id
}

fun TestEntityManager.persistStallRatingVote(
    stallRatingId: Long,
    voterId: Long,
    helpful: Boolean = true,
    createdAt: Instant = Instant.parse("2026-01-01T00:00:00Z")
): Long {
    val stallRating = requireNotNull(find(StallRatingEntry::class.java, stallRatingId))
    val entry = persistAndFlush(
        StallRatingVoteEntry(
            stallRating = stallRating,
            voterId = voterId,
            voteType = if (helpful) RatingVoteType.HELPFUL else RatingVoteType.UNHELPFUL,
            createdAt = createdAt
        )
    )
    return entry.id
}
