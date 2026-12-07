package com.rubp.whattoeat.server.feature.rating.data

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface StallRatingVoteRepository : JpaRepository<StallRatingVoteEntry, Long> {
    @Query(
        """
            select vote
            from StallRatingVoteEntry vote
            where vote.stallRating.id = :stallRatingId
            and vote.voter.id = :voterId
        """
    )
    fun findByStallRatingIdAndVoterId(
        @Param("stallRatingId") stallRatingId: Long,
        @Param("voterId") voterId: Long
    ): StallRatingVoteEntry?

    @Query(
        """
            select vote
            from StallRatingVoteEntry vote
            where vote.stallRating.id in :stallRatingIds
            and vote.voter.id = :voterId
        """
    )
    fun findByStallRatingIdInAndVoterId(
        @Param("stallRatingIds") stallRatingIds: Collection<Long>,
        @Param("voterId") voterId: Long
    ): List<StallRatingVoteEntry>
}
