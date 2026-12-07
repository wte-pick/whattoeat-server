package com.rubp.whattoeat.server.feature.rating.service

import com.rubp.whattoeat.server.core.transaction.onTransactionCommitted
import com.rubp.whattoeat.server.core.transaction.onTransactionRolledBack
import com.rubp.whattoeat.server.feature.account.data.AccountRepository
import com.rubp.whattoeat.server.feature.dish.service.DishService
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.service.ModerationService
import com.rubp.whattoeat.server.feature.rating.data.DishRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.DishRatingRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingCooldownRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingUpdatedDishRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingUpdatedStallRepository
import com.rubp.whattoeat.server.feature.rating.data.StallRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingRepository
import com.rubp.whattoeat.server.feature.rating.domain.RatingModerationPayload
import com.rubp.whattoeat.server.feature.rating.exception.RatingCooldownException
import com.rubp.whattoeat.server.feature.rating.exception.RatingDishAlreadyExistsException
import com.rubp.whattoeat.server.feature.rating.exception.RatingDishUnavailableException
import com.rubp.whattoeat.server.feature.rating.exception.RatingForbiddenException
import com.rubp.whattoeat.server.feature.rating.exception.RatingNotFoundException
import com.rubp.whattoeat.server.feature.rating.model.SubmitRatingRequest
import com.rubp.whattoeat.server.feature.rating.model.SubmitRatingResponse
import com.rubp.whattoeat.server.feature.stall.service.StallService
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant

@Service
class RatingService(
    private val stallRatingRepository: StallRatingRepository,
    private val dishRatingRepository: DishRatingRepository,
    private val ratingCooldownRepository: RatingCooldownRepository,
    private val ratingUpdatedStallRepository: RatingUpdatedStallRepository,
    private val ratingUpdatedDishRepository: RatingUpdatedDishRepository,
    private val accountRepository: AccountRepository,
    private val stallService: StallService,
    private val dishService: DishService,
    private val moderationService: ModerationService,
    private val clock: Clock
) {
    private val log = LoggerFactory.getLogger(RatingService::class.java)

    @Transactional
    fun submitRating(commenterId: Long, stallId: Long, request: SubmitRatingRequest): SubmitRatingResponse {
        val stall = stallService.requireActiveStall(stallId)
        val dishes = dishService.findDishesByIds(stallId, request.dishIds)
        if (dishes.size != request.dishIds.size) throw RatingDishUnavailableException()

        if (request.newDishes.isNotEmpty()) {
            val existingNames = dishService.findExistingDishNames(stallId, request.newDishes)
            val conflictingNames = request.newDishes.filter { it in existingNames }
            if (conflictingNames.isNotEmpty()) throw RatingDishAlreadyExistsException(conflictingNames)
        }

        val now = Instant.now(clock)
        if (!ratingCooldownRepository.tryStartCooldown(commenterId, stallId, now)) throw RatingCooldownException()

        onTransactionRolledBack {
            try {
                ratingCooldownRepository.clearCooldown(commenterId, stallId, now)
            } catch (exception: Exception) {
                log.warn("Failed to clear rating cooldown for commenter {} at stall {}", commenterId, stallId, exception)
            }
        }

        if (request.comment != null || request.newDishes.isNotEmpty()) {
            val moderation = moderationService.submitModeration(
                submitterId = commenterId,
                operation = ModerationOperation.CREATE,
                resourceType = ModerationResourceType.RATING,
                payload = RatingModerationPayload(
                    stallId, request.score, request.comment, request.anonymous, request.dishIds, request.newDishes
                ),
                createdAt = now
            )
            return SubmitRatingResponse(published = false, ratingId = null, moderation = moderation)
        }

        val commenter = accountRepository.getReferenceById(commenterId)
        val stallRating = stallRatingRepository.save(
            StallRatingEntry(
                stall = stall,
                commenter = commenter,
                score = request.score,
                comment = null,
                anonymous = request.anonymous,
                createdAt = now
            )
        )
        if (dishes.isNotEmpty()) {
            dishRatingRepository.saveAll(dishes.map { DishRatingEntry(stallRating = stallRating, dish = it) })
        }
        val dishIds = dishes.map { it.id }
        onTransactionCommitted {
            try {
                ratingUpdatedStallRepository.add(stall.id)
                ratingUpdatedDishRepository.addAll(dishIds)
            } catch (exception: Exception) {
                log.warn("Failed to mark updated ratings for stall {} and dishes {}", stall.id, dishIds, exception)
            }
        }
        return SubmitRatingResponse(published = true, ratingId = stallRating.id, moderation = null)
    }

    @Transactional
    fun deleteRating(commenterId: Long, ratingId: Long) {
        val rating = stallRatingRepository.findByIdForUpdate(ratingId) ?: throw RatingNotFoundException()
        if (rating.commenter.id != commenterId) throw RatingForbiddenException()

        val stallId = rating.stall.id
        val createdAt = rating.createdAt
        val dishIds = dishRatingRepository.findDishIdsByStallRatingId(ratingId)
        stallRatingRepository.delete(rating)

        onTransactionCommitted {
            try {
                ratingUpdatedStallRepository.add(stallId)
                ratingUpdatedDishRepository.addAll(dishIds)
            } catch (exception: Exception) {
                log.warn("Failed to mark updated ratings for stall {} and dishes {}", stallId, dishIds, exception)
            }
            try {
                ratingCooldownRepository.clearCooldown(commenterId, stallId, createdAt)
            } catch (exception: Exception) {
                log.warn("Failed to clear rating cooldown for commenter {} at stall {}", commenterId, stallId, exception)
            }
        }
    }
}
