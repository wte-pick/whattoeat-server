package com.rubp.whattoeat.server.feature.dish.data

import com.rubp.whattoeat.server.core.model.ResourceRatingSummary
import com.rubp.whattoeat.server.core.text.normalizeName
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.transaction.annotation.Transactional

interface DishRepository : JpaRepository<DishEntry, Long> {
    @Query(
        """
        select dish
        from DishEntry dish
        where dish.stallId = :stallId
        order by dish.id
        """
    )
    fun findByStallId(@Param("stallId") stallId: Long): List<DishEntry>

    @Query(
        """
        select dish.id
        from DishEntry dish
        where dish.stallId = :stallId
        and dish.id in :ids
        order by dish.id
        """
    )
    fun findIdsByStallIdAndIdIn(
        @Param("stallId") stallId: Long,
        @Param("ids") ids: Collection<Long>
    ): List<Long>

    @Query(
        """
        select dish
        from DishEntry dish
        where dish.stallId = :stallId
        and dish.normalizedName in :normalizedNames
        order by dish.id
        """
    )
    fun findByStallIdAndNormalizedNameIn(
        @Param("stallId") stallId: Long,
        @Param("normalizedNames") normalizedNames: Collection<String>
    ): List<DishEntry>

    fun existsByStallIdAndNormalizedName(stallId: Long, normalizedName: String): Boolean

    @Query(
        """
        select dish.id
        from DishEntry dish
        where dish.stallId = :stallId
        and dish.normalizedName = :normalizedName
        """
    )
    fun findIdByStallIdAndNormalizedName(
        @Param("stallId") stallId: Long,
        @Param("normalizedName") normalizedName: String
    ): Long?

    @Query(
        value = """
        select name
        from dish
        where id = :id
        for update
        """,
        nativeQuery = true
    )
    fun findNameByIdForUpdate(@Param("id") id: Long): String?

    fun updateNameById(id: Long, name: String): Int =
        updateNameById(id, name, name.normalizeName())

    @Modifying
    @Transactional
    @Query(
        value = """
        update dish
        set name = :name,
            normalized_name = :normalizedName
        where id = :id
        """,
        nativeQuery = true
    )
    fun updateNameById(
        @Param("id") id: Long,
        @Param("name") name: String,
        @Param("normalizedName") normalizedName: String
    ): Int

    @Query(
        """
        select dish.id, dish.averageScore, dish.ratingCount
        from DishEntry dish
        order by dish.id
        """
    )
    fun findAllResourceRatingSummaries(): List<ResourceRatingSummary>

    @Modifying
    @Query(
        value = """
            update dish
            set average_score = :averageScore, rating_count = :ratingCount
            where id = :id
        """,
        nativeQuery = true
    )
    fun updateRatingSummaryById(
        @Param("id") id: Long,
        @Param("averageScore") averageScore: Double?,
        @Param("ratingCount") ratingCount: Long
    ): Int
}
