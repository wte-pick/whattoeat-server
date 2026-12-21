package com.rubp.whattoeat.server.feature.stall.service

import com.rubp.whattoeat.server.feature.audit.domain.AuditOperation
import com.rubp.whattoeat.server.feature.audit.domain.AuditResourceType
import com.rubp.whattoeat.server.feature.audit.service.AdminAuditService
import com.rubp.whattoeat.server.feature.stall.data.StallCategoryRepository
import com.rubp.whattoeat.server.feature.stall.data.StallEntry
import com.rubp.whattoeat.server.feature.stall.data.StallRepository
import com.rubp.whattoeat.server.feature.stall.exception.StallCategoryUnavailableException
import com.rubp.whattoeat.server.feature.stall.exception.StallNotFoundException
import com.rubp.whattoeat.server.feature.stall.exception.StallSlotOccupiedException
import com.rubp.whattoeat.server.feature.stall.model.ChangeStallActiveRequest
import com.rubp.whattoeat.server.feature.stall.model.ChangeStallPositionRequest
import com.rubp.whattoeat.server.feature.stall.model.CreateStallRequest
import com.rubp.whattoeat.server.feature.stall.model.RenameStallRequest
import com.rubp.whattoeat.server.feature.stall.model.ReplaceStallCategoriesRequest
import com.rubp.whattoeat.server.feature.stall.model.StallAdminResponse
import com.rubp.whattoeat.server.feature.stall.model.StallCategoryResponse
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class StallAdminService(
    private val stallRepository: StallRepository,
    private val stallCategoryRepository: StallCategoryRepository,
    private val stallService: StallService,
    private val adminAuditService: AdminAuditService
) {
    fun listStalls(locationId: Long?, categoryId: Long?, active: Boolean?): List<StallAdminResponse> {
        return stallRepository.findAll(locationId, categoryId, active).map { stall ->
            stall.toStallAdminResponse()
        }
    }

    fun getStall(stallId: Long): StallAdminResponse {
        val stall = stallRepository.findById(stallId).orElseThrow { StallNotFoundException() }
        return stall.toStallAdminResponse()
    }

    @Transactional(readOnly = true)
    fun listCategoriesByStallId(stallId: Long): List<StallCategoryResponse> {
        stallService.requireStall(stallId)

        return stallCategoryRepository.findByStallId(stallId).map { category ->
            StallCategoryResponse(category.id, category.name)
        }
    }

    @Transactional
    fun createStall(request: CreateStallRequest): StallAdminResponse {
        val locationName = stallService.requireStallLocationName(request.locationId)
        val stall = stallRepository.save(
            StallEntry(name = request.name, locationId = request.locationId, active = false)
        )
        val slots = stallService.insertSlots(stall.id, request.slots)
        adminAuditService.record(
            AuditOperation.CREATE,
            AuditResourceType.STALL,
            stall.id,
            "audit.stall.create",
            stall.name,
            locationName,
            slots
        )

        return stall.toStallAdminResponse(slots)
    }

    @Transactional
    fun renameStall(stallId: Long, request: RenameStallRequest) {
        val oldName = stallRepository.findNameByIdForUpdate(stallId) ?: throw StallNotFoundException()
        if (oldName == request.name) return

        stallRepository.updateNameById(stallId, request.name)
        adminAuditService.record(
            AuditOperation.UPDATE,
            AuditResourceType.STALL,
            stallId,
            "audit.stall.rename",
            oldName,
            request.name
        )
    }

    @Transactional
    fun changeStallPosition(stallId: Long, request: ChangeStallPositionRequest) {
        val active = stallRepository.findActiveByIdForUpdate(stallId) ?: throw StallNotFoundException()
        val locationName = stallService.requireStallLocationName(request.locationId)
        if (active && stallRepository.existsOccupiedSlots(stallId, request.locationId, request.slots)) {
            throw StallSlotOccupiedException()
        }

        stallRepository.deleteSlotsByStallId(stallId)
        stallRepository.updateLocationById(stallId, request.locationId)
        val slots = stallService.insertSlots(stallId, request.slots)
        adminAuditService.record(
            AuditOperation.UPDATE,
            AuditResourceType.STALL,
            stallId,
            "audit.stall.position_updated",
            locationName,
            slots
        )
    }

    @Transactional
    fun changeStallActive(stallId: Long, request: ChangeStallActiveRequest) {
        if (request.active && stallRepository.existsOccupiedSlots(stallId)) {
            throw StallSlotOccupiedException()
        }
        if (stallRepository.updateActiveById(stallId, request.active) == 0) {
            throw StallNotFoundException()
        }
        adminAuditService.record(
            AuditOperation.UPDATE,
            AuditResourceType.STALL,
            stallId,
            if (request.active) "audit.stall.activate" else "audit.stall.deactivate"
        )
    }

    @Transactional
    fun replaceCategories(stallId: Long, request: ReplaceStallCategoriesRequest) {
        if (stallRepository.findIdForUpdate(stallId) == null) {
            throw StallNotFoundException()
        }

        stallCategoryRepository.deleteLinksByStallId(stallId)
        val categoryIds = request.categoryIds
        if (categoryIds.isNotEmpty()) {
            val inserted = stallCategoryRepository.insertLinks(stallId, categoryIds)
            if (inserted != categoryIds.size) {
                throw StallCategoryUnavailableException()
            }
        }
        adminAuditService.record(
            AuditOperation.UPDATE,
            AuditResourceType.STALL,
            stallId,
            "audit.stall.categories_updated",
            categoryIds.sorted()
        )
    }

    @Transactional
    fun deleteStall(stallId: Long) {
        stallRepository.findIdForUpdate(stallId) ?: throw StallNotFoundException()
        stallCategoryRepository.deleteLinksByStallId(stallId)
        stallRepository.deleteById(stallId)
        adminAuditService.record(
            AuditOperation.DELETE,
            AuditResourceType.STALL,
            stallId,
            "audit.stall.delete",
            stallId
        )
    }

    private fun StallEntry.toStallAdminResponse(
        slots: List<Int> = this.slots.map { it.slot }
    ): StallAdminResponse = StallAdminResponse(
        id = id,
        slots = slots,
        name = name,
        locationId = locationId,
        active = active,
        averageScore = averageScore,
        ratingCount = ratingCount
    )
}
