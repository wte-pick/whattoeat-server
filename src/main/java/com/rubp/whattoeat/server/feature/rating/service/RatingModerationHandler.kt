package com.rubp.whattoeat.server.feature.rating.service

import com.rubp.whattoeat.server.core.transaction.onTransactionCommitted
import com.rubp.whattoeat.server.feature.account.data.AccountRepository
import com.rubp.whattoeat.server.feature.dish.service.DishService
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.service.ModerationHandler
import com.rubp.whattoeat.server.feature.rating.data.DishRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.DishRatingRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingUpdatedDishRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingUpdatedStallRepository
import com.rubp.whattoeat.server.feature.rating.data.StallRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingRepository
import com.rubp.whattoeat.server.feature.rating.domain.RatingModerationPayload
import com.rubp.whattoeat.server.feature.stall.service.StallService
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue
import java.time.Instant

@Service
class RatingModerationHandler(
    private val stallService: StallService,
    private val dishService: DishService,
    private val accountRepository: AccountRepository,
    private val stallRatingRepository: StallRatingRepository,
    private val dishRatingRepository: DishRatingRepository,
    private val ratingUpdatedStallRepository: RatingUpdatedStallRepository,
    private val ratingUpdatedDishRepository: RatingUpdatedDishRepository,
    jsonMapper: JsonMapper
) : ModerationHandler(jsonMapper = jsonMapper) {

    override val resourceType: ModerationResourceType = ModerationResourceType.RATING
    private val log = LoggerFactory.getLogger(RatingModerationHandler::class.java)

    @Transactional(propagation = Propagation.MANDATORY)
    override fun apply(
        operation: ModerationOperation,
        resourceId: Long?,
        submitterId: Long,
        createdAt: Instant,
        payloadJson: String
    ): Long {
        check(operation == ModerationOperation.CREATE) { "Unsupported rating moderation operation: $operation" }

        val payload = jsonMapper.readValue<RatingModerationPayload>(payloadJson)
        val stall = stallService.requireActiveStall(payload.stallId)
        val existingDishes = dishService.findDishesByIds(stall.id, payload.dishIds)
        val createdDishes = dishService.findOrCreateDishes(stall, payload.newDishes)
        val dishes = (existingDishes + createdDishes).distinctBy { it.id }

        val commenter = accountRepository.getReferenceById(submitterId)
        val stallRating = stallRatingRepository.save(
            StallRatingEntry(
                stall = stall,
                commenter = commenter,
                score = payload.score,
                comment = payload.comment,
                anonymous = payload.anonymous,
                createdAt = createdAt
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
        return stallRating.id
    }
}
