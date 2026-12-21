package com.rubp.whattoeat.server.feature.stall.service

import com.rubp.whattoeat.server.core.model.RatingSummary
import com.rubp.whattoeat.server.core.model.ResourceRatingSummary
import com.rubp.whattoeat.server.feature.location.service.LocationService
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationDetails
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.service.ModerationService
import com.rubp.whattoeat.server.feature.stall.data.StallCategoryRepository
import com.rubp.whattoeat.server.feature.stall.data.StallEntry
import com.rubp.whattoeat.server.feature.stall.data.StallRepository
import com.rubp.whattoeat.server.feature.stall.domain.StallModerationPayload
import com.rubp.whattoeat.server.feature.stall.exception.LocationUnavailableException
import com.rubp.whattoeat.server.feature.stall.exception.StallNotFoundException
import com.rubp.whattoeat.server.feature.stall.model.CreateStallRequest
import com.rubp.whattoeat.server.feature.stall.model.StallCategoryResponse
import com.rubp.whattoeat.server.feature.stall.model.StallResponse
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

@Service
class StallService(
    private val stallRepository: StallRepository,
    private val stallCategoryRepository: StallCategoryRepository,
    private val locationService: LocationService,
    private val moderationService: ModerationService
) {
    fun listStalls(categoryId: Long?, locationId: Long?): List<StallResponse> {
        return stallRepository.findAll(locationId = locationId, categoryId = categoryId, active = true).map { stall ->
            stall.toStallResponse()
        }
    }

    fun getStall(stallId: Long): StallResponse {
        return getActiveStall(stallId).toStallResponse()
    }

    fun listStallRatingSummaries(): List<ResourceRatingSummary> {
        return stallRepository.findAllResourceRatingSummaries()
    }

    @Transactional(propagation = Propagation.MANDATORY)
    fun updateStallRatingSummaries(summaryMap: Map<Long, RatingSummary>) {
        summaryMap.forEach { (stallId, summary) ->
            stallRepository.updateRatingSummaryById(stallId, summary.averageScore, summary.ratingCount)
        }
    }

    @Transactional
    fun submitStall(submitterId: Long, request: CreateStallRequest): ModerationDetails {
        requireStallLocationName(request.locationId)

        val payload = StallModerationPayload(request.slots.toSortedSet(), request.name, request.locationId)
        return moderationService.submitModeration(
            submitterId = submitterId,
            operation = ModerationOperation.CREATE,
            resourceType = ModerationResourceType.STALL,
            payload = payload
        )
    }

    internal fun createStall(slots: Set<Int>, name: String, locationId: Long): Long {
        requireStallLocationName(locationId)
        val stall = stallRepository.save(StallEntry(name = name, locationId = locationId, active = false))
        insertSlots(stall.id, slots)
        return stall.id
    }

    internal fun insertSlots(stallId: Long, slots: Set<Int>): List<Int> {
        require(slots.isNotEmpty()) { "档口至少需要一个铺位" }
        val sortedSlots = slots.sorted()
        for (slot in sortedSlots) {
            if (stallRepository.insertSlot(stallId, slot) != 1) throw StallNotFoundException()
        }
        return sortedSlots
    }

    fun listCategories(): List<StallCategoryResponse> {
        return stallCategoryRepository.findAllByOrderByIdAsc().map { category ->
            StallCategoryResponse(category.id, category.name)
        }
    }

    fun listCategoriesByStallId(stallId: Long): List<StallCategoryResponse> {
        requireActiveStall(stallId)

        return stallCategoryRepository.findByStallId(stallId).map { category ->
            StallCategoryResponse(category.id, category.name)
        }
    }

    fun requireStall(stallId: Long) {
        if (!stallRepository.existsById(stallId)) throw StallNotFoundException()
    }

    fun isStallActive(stallId: Long): Boolean = stallRepository.existsByIdAndActiveTrue(stallId)

    fun requireActiveStall(stallId: Long) {
        if (!isStallActive(stallId)) throw StallNotFoundException()
    }

    private fun getActiveStall(stallId: Long): StallEntry {
        val stall = stallRepository.findById(stallId).orElseThrow { StallNotFoundException() }
        if (!stall.active) {
            throw StallNotFoundException()
        }
        return stall
    }

    internal fun requireStallLocationName(locationId: Long): String {
        return locationService.findLocationNameById(locationId) ?: throw LocationUnavailableException()
    }

    private fun StallEntry.toStallResponse(): StallResponse = StallResponse(
        id = id,
        slots = slots.map { it.slot },
        name = name,
        locationId = locationId,
        averageScore = averageScore,
        ratingCount = ratingCount
    )
}
