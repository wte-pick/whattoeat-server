package com.rubp.whattoeat.server.feature.rating.data

import com.rubp.whattoeat.server.feature.rating.domain.RatingScoreRecord
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant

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
            select rating
            from StallRatingEntry rating
            join fetch rating.commenter
            where rating.stall.id = :stallId
            and rating.createdAt <= :createdAt
            and (
                rating.createdAt < :createdAt
                or (
                    rating.createdAt = :createdAt
                    and rating.id < :id
                )
            )
            order by rating.createdAt desc, rating.id desc
            limit :size
        """
    )
    fun findLatestAfterByStallId(
        @Param("stallId") stallId: Long,
        @Param("createdAt") createdAt: Instant,
        @Param("id") id: Long,
        @Param("size") size: Int
    ): List<StallRatingEntry>

    @Query(
        """
            select rating
            from StallRatingEntry rating
            join fetch rating.commenter
            where rating.stall.id = :stallId
            order by rating.createdAt desc, rating.id desc
            limit :size
        """
    )
    fun findLatestByStallId(
        @Param("stallId") stallId: Long,
        @Param("size") size: Int
    ): List<StallRatingEntry>

    @Query(
        """
            select rating
            from StallRatingEntry rating
            join fetch rating.commenter
            where rating.stall.id = :stallId
            and rating.createdAt >= :createdAt
            and (
                rating.createdAt > :createdAt
                or (
                    rating.createdAt = :createdAt
                    and rating.id > :id
                )
            )
            order by rating.createdAt asc, rating.id asc
            limit :size
        """
    )
    fun findOldestAfterByStallId(
        @Param("stallId") stallId: Long,
        @Param("createdAt") createdAt: Instant,
        @Param("id") id: Long,
        @Param("size") size: Int
    ): List<StallRatingEntry>

    @Query(
        """
            select rating
            from StallRatingEntry rating
            join fetch rating.commenter
            where rating.stall.id = :stallId
            order by rating.createdAt asc, rating.id asc
            limit :size
        """
    )
    fun findOldestByStallId(
        @Param("stallId") stallId: Long,
        @Param("size") size: Int
    ): List<StallRatingEntry>

    @Query(
        """
            select rating
            from StallRatingEntry rating
            join fetch rating.commenter
            where rating.stall.id = :stallId
            and rating.hotScore <= :hotScore
            and (
                rating.hotScore < :hotScore
                or (
                    rating.hotScore = :hotScore
                    and rating.helpfulCount < :helpfulCount
                )
                or (
                    rating.hotScore = :hotScore
                    and rating.helpfulCount = :helpfulCount
                    and rating.createdAt < :createdAt
                )
                or (
                    rating.hotScore = :hotScore
                    and rating.helpfulCount = :helpfulCount
                    and rating.createdAt = :createdAt
                    and rating.id < :id
                )
            )
            order by rating.hotScore desc, rating.helpfulCount desc, rating.createdAt desc, rating.id desc
            limit :size
        """
    )
    fun findHotAfterByStallId(
        @Param("stallId") stallId: Long,
        @Param("hotScore") hotScore: Double,
        @Param("helpfulCount") helpfulCount: Long,
        @Param("createdAt") createdAt: Instant,
        @Param("id") id: Long,
        @Param("size") size: Int
    ): List<StallRatingEntry>

    @Query(
        """
            select rating
            from StallRatingEntry rating
            join fetch rating.commenter
            where rating.stall.id = :stallId
            order by rating.hotScore desc, rating.helpfulCount desc, rating.createdAt desc, rating.id desc
            limit :size
        """
    )
    fun findHotByStallId(
        @Param("stallId") stallId: Long,
        @Param("size") size: Int
    ): List<StallRatingEntry>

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
