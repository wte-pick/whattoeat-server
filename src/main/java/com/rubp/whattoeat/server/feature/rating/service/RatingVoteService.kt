package com.rubp.whattoeat.server.feature.rating.service

import com.rubp.whattoeat.server.feature.rating.data.StallRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingRepository
import com.rubp.whattoeat.server.feature.rating.data.StallRatingVoteEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingVoteRepository
import com.rubp.whattoeat.server.feature.rating.domain.RatingVoteType
import com.rubp.whattoeat.server.feature.rating.domain.calculateHotScore
import com.rubp.whattoeat.server.feature.rating.exception.RatingNotFoundException
import com.rubp.whattoeat.server.feature.rating.model.RatingVoteResponse
import com.rubp.whattoeat.server.feature.stall.service.StallService
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant

@Service
class RatingVoteService(
    private val stallRatingRepository: StallRatingRepository,
    private val stallRatingVoteRepository: StallRatingVoteRepository,
    private val stallService: StallService,
    private val clock: Clock,
    @param:Value($$"${rating.hot-score.z-score}") private val zScore: Double,
    @param:Value($$"${rating.hot-score.prior-helpful}") private val priorHelpful: Double,
    @param:Value($$"${rating.hot-score.prior-unhelpful}") private val priorUnhelpful: Double
) {
    init {
        require(zScore.isFinite() && zScore >= 0.0) {
            "RATING_HOT_SCORE_Z_SCORE must be finite and >= 0"
        }
        require(priorHelpful.isFinite() && priorHelpful >= 0.0) {
            "RATING_HOT_SCORE_PRIOR_HELPFUL must be finite and >= 0"
        }
        require(priorUnhelpful.isFinite() && priorUnhelpful >= 0.0) {
            "RATING_HOT_SCORE_PRIOR_UNHELPFUL must be finite and >= 0"
        }
    }

    @Transactional
    fun voteRating(voterId: Long, ratingId: Long, voteType: RatingVoteType): RatingVoteResponse {
        val rating = requireActiveRatingForUpdate(ratingId)
        val existingVote = stallRatingVoteRepository.findByStallRatingIdAndVoterId(ratingId, voterId)

        if (existingVote == null) {
            stallRatingVoteRepository.save(
                StallRatingVoteEntry(
                    stallRating = rating,
                    voterId = voterId,
                    voteType = voteType,
                    createdAt = Instant.now(clock)
                )
            )
            adjustVoteCount(rating, voteType, 1L)
            refreshHotScore(rating)
        } else if (existingVote.voteType != voteType) {
            adjustVoteCount(rating, existingVote.voteType, -1L)
            adjustVoteCount(rating, voteType, 1L)
            existingVote.voteType = voteType
            refreshHotScore(rating)
        }

        return RatingVoteResponse(myVote = voteType, helpfulCount = rating.helpfulCount)
    }

    @Transactional
    fun removeVote(voterId: Long, ratingId: Long): RatingVoteResponse {
        val rating = requireActiveRatingForUpdate(ratingId)
        val existingVote = stallRatingVoteRepository.findByStallRatingIdAndVoterId(ratingId, voterId)

        if (existingVote != null) {
            stallRatingVoteRepository.delete(existingVote)
            adjustVoteCount(rating, existingVote.voteType, -1L)
            refreshHotScore(rating)
        }

        return RatingVoteResponse(myVote = null, helpfulCount = rating.helpfulCount)
    }

    private fun requireActiveRatingForUpdate(ratingId: Long): StallRatingEntry {
        val rating = stallRatingRepository.findByIdForUpdate(ratingId) ?: throw RatingNotFoundException()
        if (!stallService.isStallActive(rating.stallId)) throw RatingNotFoundException()
        return rating
    }

    private fun adjustVoteCount(rating: StallRatingEntry, voteType: RatingVoteType, delta: Long) {
        when (voteType) {
            RatingVoteType.HELPFUL -> rating.helpfulCount += delta
            RatingVoteType.UNHELPFUL -> rating.unhelpfulCount += delta
        }
    }

    private fun refreshHotScore(rating: StallRatingEntry) {
        rating.hotScore = calculateHotScore(
            rating.helpfulCount,
            rating.unhelpfulCount,
            zScore,
            priorHelpful,
            priorUnhelpful
        )
    }
}
