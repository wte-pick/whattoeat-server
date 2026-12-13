package com.rubp.whattoeat.server.feature.dish.service

import com.rubp.whattoeat.server.feature.dish.data.DishEntry
import com.rubp.whattoeat.server.feature.dish.data.DishRepository
import com.rubp.whattoeat.server.feature.dish.domain.DishModerationPayload
import com.rubp.whattoeat.server.feature.dish.exception.DishAlreadyExistsException
import com.rubp.whattoeat.server.feature.dish.exception.DishNotFoundException
import com.rubp.whattoeat.server.feature.dish.model.DishRequest
import com.rubp.whattoeat.server.feature.dish.model.DishResponse
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.model.ModerationResponse
import com.rubp.whattoeat.server.feature.moderation.service.ModerationService
import com.rubp.whattoeat.server.feature.rating.domain.RatingSummary
import com.rubp.whattoeat.server.feature.rating.domain.ResourceRatingSummary
import com.rubp.whattoeat.server.feature.stall.service.StallService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

@Service
class DishService(
    private val dishRepository: DishRepository,
    private val stallService: StallService,
    private val moderationService: ModerationService
) {
    fun listDishes(stallId: Long): List<DishResponse> {
        stallService.requireActiveStall(stallId)
        return dishRepository.findByStallId(stallId).map { dish ->
            DishResponse(dish.id, dish.name, dish.averageScore, dish.ratingCount)
        }
    }

    fun findExistingDishIds(stallId: Long, dishIds: List<Long>): List<Long> {
        if (dishIds.isEmpty()) return emptyList()
        return dishRepository.findIdsByStallIdAndIdIn(stallId, dishIds)
    }

    fun findExistingDishNames(stallId: Long, names: List<String>): Set<String> {
        if (names.isEmpty()) return emptySet()
        return dishRepository.findByStallIdAndNameIn(stallId, names).mapTo(mutableSetOf()) { it.name }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    fun findOrCreateDishes(stallId: Long, names: List<String>): List<Long> {
        val distinctNames = names.distinct()
        if (distinctNames.isEmpty()) return emptyList()

        val existingIdsByName = dishRepository.findByStallIdAndNameIn(stallId, distinctNames)
            .associate { it.name to it.id }
        return distinctNames.map { name ->
            existingIdsByName[name] ?: dishRepository.save(DishEntry(name = name, stallId = stallId)).id
        }
    }

    fun listDishRatingSummaries(): List<ResourceRatingSummary> {
        return dishRepository.findAllResourceRatingSummaries()
    }

    @Transactional(propagation = Propagation.MANDATORY)
    fun updateDishRatingSummaries(summaryMap: Map<Long, RatingSummary>) {
        summaryMap.forEach { (dishId, summary) ->
            dishRepository.updateRatingSummaryById(dishId, summary.averageScore, summary.ratingCount)
        }
    }

    @Transactional
    fun submitDish(
        submitterId: Long,
        stallId: Long,
        request: DishRequest
    ): ModerationResponse {
        stallService.requireActiveStall(stallId)
        if (dishRepository.existsByStallIdAndName(stallId, request.name)) throw DishAlreadyExistsException()

        val payload = DishModerationPayload(request.name, stallId)
        return moderationService.submitModeration(
            submitterId = submitterId,
            operation = ModerationOperation.CREATE,
            resourceType = ModerationResourceType.DISH,
            payload = payload
        )
    }

    @Transactional
    fun submitDishRename(
        submitterId: Long,
        dishId: Long,
        request: DishRequest
    ): ModerationResponse {
        val dish = dishRepository.findById(dishId).orElseThrow { DishNotFoundException() }
        stallService.requireActiveStall(dish.stallId)
        if (dish.name == request.name) throw DishAlreadyExistsException()

        val existingId = dishRepository.findIdByStallIdAndName(dish.stallId, request.name)
        if (existingId != null && existingId != dishId) throw DishAlreadyExistsException()

        return moderationService.submitModeration(
            submitterId = submitterId,
            operation = ModerationOperation.UPDATE,
            resourceType = ModerationResourceType.DISH,
            payload = DishModerationPayload(name = request.name, stallId = dish.stallId),
            resourceId = dishId
        )
    }
}
