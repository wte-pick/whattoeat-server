package com.rubp.whattoeat.server.feature.stall.data

import com.rubp.whattoeat.server.core.model.ResourceRatingSummary
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.transaction.annotation.Transactional

interface StallRepository : JpaRepository<StallEntry, Long> {
    fun existsByIdAndActiveTrue(id: Long): Boolean

    @Query(
        """
            select stall
            from StallEntry stall
            where (:locationId is null or stall.locationId = :locationId)
            and (:active is null or stall.active = :active)
            and (:categoryId is null or exists (
                select 1
                from stall.categories category
                where category.id = :categoryId
            ))
            order by stall.locationId, stall.slot, stall.id
        """
    )
    fun findAll(
        @Param("locationId") locationId: Long?,
        @Param("categoryId") categoryId: Long?,
        @Param("active") active: Boolean?
    ): List<StallEntry>

    @Query(
        value = """
        select name
        from stall
        where id = :id
        for update
        """,
        nativeQuery = true
    )
    fun findNameByIdForUpdate(@Param("id") id: Long): String?

    @Modifying
    @Query(
        value = """
        update stall
        set name = :name
        where id = :id
        """,
        nativeQuery = true
    )
    fun updateNameById(@Param("id") id: Long, @Param("name") name: String): Int

    @Modifying
    @Transactional
    @Query(
        value = """
        update stall
        set slot = coalesce(:slot, slot),
            name = coalesce(:name, name),
            location_id = coalesce(:locationId, location_id)
        where id = :id
        """,
        nativeQuery = true
    )
    fun updateById(
        @Param("id") id: Long,
        @Param("slot") slot: Int?,
        @Param("name") name: String?,
        @Param("locationId") locationId: Long?
    ): Int

    @Modifying
    @Transactional
    @Query(
        value = """
        update stall
        set active = :active
        where id = :id
        """,
        nativeQuery = true
    )
    fun updateActiveById(@Param("id") id: Long, @Param("active") active: Boolean): Int

    @Query(
        """
        select stall.id, stall.averageScore, stall.ratingCount
        from StallEntry stall
        order by stall.id
        """
    )
    fun findAllResourceRatingSummaries(): List<ResourceRatingSummary>

    @Modifying
    @Query(
        value = """
            update stall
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

    @Query(
        value = """
        select id
        from stall
        where id = :id
        for update
        """,
        nativeQuery = true
    )
    fun findIdForUpdate(@Param("id") id: Long): Long?
}
