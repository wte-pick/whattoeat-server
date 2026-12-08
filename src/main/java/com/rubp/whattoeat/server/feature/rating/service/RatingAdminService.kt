package com.rubp.whattoeat.server.feature.rating.service

import com.rubp.whattoeat.server.core.transaction.onTransactionCommitted
import com.rubp.whattoeat.server.feature.audit.domain.AuditOperation
import com.rubp.whattoeat.server.feature.audit.domain.AuditResourceType
import com.rubp.whattoeat.server.feature.audit.service.AdminAuditService
import com.rubp.whattoeat.server.feature.rating.data.DishRatingRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingUpdatedDishRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingUpdatedStallRepository
import com.rubp.whattoeat.server.feature.rating.data.StallRatingRepository
import com.rubp.whattoeat.server.feature.rating.exception.RatingNotFoundException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class RatingAdminService(
    private val stallRatingRepository: StallRatingRepository,
    private val dishRatingRepository: DishRatingRepository,
    private val ratingUpdatedStallRepository: RatingUpdatedStallRepository,
    private val ratingUpdatedDishRepository: RatingUpdatedDishRepository,
    private val adminAuditService: AdminAuditService
) {
    private val log = LoggerFactory.getLogger(RatingAdminService::class.java)

    @Transactional
    fun deleteRating(ratingId: Long) {
        val rating = stallRatingRepository.findByIdForUpdate(ratingId) ?: throw RatingNotFoundException()

        val stallId = rating.stall.id
        val dishIds = dishRatingRepository.findDishIdsByStallRatingId(ratingId)
        stallRatingRepository.delete(rating)

        adminAuditService.record(
            AuditOperation.DELETE,
            AuditResourceType.RATING,
            ratingId,
            "audit.rating.delete",
            ratingId,
            stallId
        )

        onTransactionCommitted {
            try {
                ratingUpdatedStallRepository.add(stallId)
                ratingUpdatedDishRepository.addAll(dishIds)
            } catch (exception: Exception) {
                log.warn("Failed to mark updated ratings for stall {} and dishes {}", stallId, dishIds, exception)
            }
        }
    }
}
