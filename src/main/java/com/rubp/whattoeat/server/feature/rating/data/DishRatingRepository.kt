package com.rubp.whattoeat.server.feature.rating.data

import com.rubp.whattoeat.server.feature.rating.domain.RatingScoreRecord
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface DishRatingRepository : JpaRepository<DishRatingEntry, Long> {
    @Query(
        """
            select dishRating.dishId
            from DishRatingEntry dishRating
            where dishRating.stallRating.id = :stallRatingId
            order by dishRating.dishId
        """
    )
    fun findDishIdsByStallRatingId(@Param("stallRatingId") stallRatingId: Long): List<Long>

    @Query(
        value = """
            select dr.stall_rating_id, dr.dish_id, d.name
            from dish_rating dr
            join dish d on d.id = dr.dish_id
            where dr.stall_rating_id in (:stallRatingIds)
            order by dr.dish_id
        """,
        nativeQuery = true
    )
    fun findDishesByStallRatingIds(@Param("stallRatingIds") stallRatingIds: Collection<Long>): List<RatingDishProjection>

    @Query(
        """
            select dishRating.dishId, stallRating.commenterId, stallRating.score
            from DishRatingEntry dishRating
            join dishRating.stallRating stallRating
            where dishRating.dishId in :updatedDishIds
            order by stallRating.createdAt desc, stallRating.id desc
        """
    )
    fun findScoreRecords(@Param("updatedDishIds") updatedDishIds: List<Long>): List<RatingScoreRecord>

    @Query(
        """
            select dishRating.dishId, stallRating.commenterId, stallRating.score
            from DishRatingEntry dishRating
            join dishRating.stallRating stallRating
            order by stallRating.createdAt desc, stallRating.id desc
        """
    )
    fun findAllScoreRecords(): List<RatingScoreRecord>
}
