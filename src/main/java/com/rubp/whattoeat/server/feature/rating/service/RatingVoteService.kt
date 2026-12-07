package com.rubp.whattoeat.server.feature.rating.service

import com.rubp.whattoeat.server.feature.account.data.AccountRepository
import com.rubp.whattoeat.server.feature.rating.data.StallRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingRepository
import com.rubp.whattoeat.server.feature.rating.data.StallRatingVoteEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingVoteRepository
import com.rubp.whattoeat.server.feature.rating.domain.RatingVoteType
import com.rubp.whattoeat.server.feature.rating.domain.calculateHotScore
import com.rubp.whattoeat.server.feature.rating.exception.RatingNotFoundException
import com.rubp.whattoeat.server.feature.rating.model.RatingVoteResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant

@Service
class RatingVoteService(
    private val stallRatingRepository: StallRatingRepository,
    private val stallRatingVoteRepository: StallRatingVoteRepository,
    private val accountRepository: AccountRepository,
    private val clock: Clock,
    @param:Value($$"${rating.hot-score.z-score}") private val zScore: Double,
    @param:Value($$"${rating.hot-score.prior-helpful}") private val priorHelpful: Double,
    @param:Value($$"${rating.hot-score.prior-unhelpful}") private val priorUnhelpful: Double
) {
    init {
        require(zScore.isFinite() && zScore >= 0.0) { "HotScore zScore must be finite and non-negative" }
        require(priorHelpful.isFinite() && priorHelpful >= 0.0 && priorUnhelpful.isFinite() && priorUnhelpful >= 0.0) {
            "HotScore prior counts must be finite and non-negative"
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
                    voter = accountRepository.getReferenceById(voterId),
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
        if (!rating.stall.active) throw RatingNotFoundException()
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
