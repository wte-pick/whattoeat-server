package com.rubp.whattoeat.server.feature.rating.data

import com.rubp.whattoeat.server.feature.rating.domain.RatingScoreRecord
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface StallRatingRepository : JpaRepository<StallRatingEntry, Long> {
    @Query(
        value = """
            select *
            from stall_rating
            where id = :id
            for update
        """,
        nativeQuery = true
    )
    fun findByIdForUpdate(@Param("id") id: Long): StallRatingEntry?

    @Query(
        """
            select rating.stall.id, rating.commenter.id, rating.score
            from StallRatingEntry rating
            where rating.stall.id in :updatedStallIds
            order by rating.createdAt desc, rating.id desc
        """
    )
    fun findScoreRecords(@Param("updatedStallIds") updatedStallIds: List<Long>): List<RatingScoreRecord>

    @Query(
        """
            select rating.stall.id, rating.commenter.id, rating.score
            from StallRatingEntry rating
            order by rating.createdAt desc, rating.id desc
        """
    )
    fun findAllScoreRecords(): List<RatingScoreRecord>
}
