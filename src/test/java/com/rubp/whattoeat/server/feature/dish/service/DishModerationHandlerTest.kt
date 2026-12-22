package com.rubp.whattoeat.server.feature.dish.service

import com.rubp.whattoeat.server.feature.dish.data.DishEntry
import com.rubp.whattoeat.server.feature.dish.data.DishRepository
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.stall.service.StallService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import tools.jackson.databind.json.JsonMapper
import java.time.Instant

class DishModerationHandlerTest {

    private val payload = """{"name":"东坡肉","stallId":12}"""
    private val dishRepository = mock(DishRepository::class.java)
    private val stallService = mock(StallService::class.java)
    private val handler = DishModerationHandler(
        dishRepository,
        stallService,
        JsonMapper.builder().findAndAddModules().build()
    )

    @Test
    fun applyCreate_shouldCheckActiveStallAndSaveDishWithItsId() {
        `when`(dishRepository.save(any(DishEntry::class.java))).thenAnswer {
            it.getArgument<DishEntry>(0).apply { id = 7L }
        }

        val dishId = handler.apply(ModerationOperation.CREATE, null, 1L, Instant.EPOCH, payload)

        assertEquals(7L, dishId)
        val order = inOrder(stallService, dishRepository)
        order.verify(stallService).requireActiveStall(12L)
        val dish = ArgumentCaptor.forClass(DishEntry::class.java)
        order.verify(dishRepository).save(dish.capture())
        assertEquals(12L, dish.value.stallId)
        assertEquals("东坡肉", dish.value.name)
        assertEquals("东坡肉", dish.value.normalizedName)
    }

    @Test
    fun applyUpdate_shouldRenameFromCurrentName() {
        val dishId = 7L
        `when`(dishRepository.findNameByIdForUpdate(dishId)).thenReturn("梅菜扣肉")

        assertEquals(
            dishId,
            handler.apply(ModerationOperation.UPDATE, dishId, 1L, Instant.EPOCH, payload)
        )

        val inOrder = inOrder(dishRepository, stallService)
        inOrder.verify(dishRepository).findNameByIdForUpdate(dishId)
        inOrder.verify(stallService).requireActiveStall(12L)
        inOrder.verify(dishRepository).updateNameById(dishId, "东坡肉")
    }

    @Test
    fun applyUpdate_shouldRenameWhenOnlyCaseChanges() {
        val dishId = 7L
        val recasePayload = """{"name":"Mapo Tofu","stallId":12}"""
        `when`(dishRepository.findNameByIdForUpdate(dishId)).thenReturn("mapo tofu")

        assertEquals(
            dishId,
            handler.apply(ModerationOperation.UPDATE, dishId, 1L, Instant.EPOCH, recasePayload)
        )

        val inOrder = inOrder(dishRepository, stallService)
        inOrder.verify(dishRepository).findNameByIdForUpdate(dishId)
        inOrder.verify(stallService).requireActiveStall(12L)
        inOrder.verify(dishRepository).updateNameById(dishId, "Mapo Tofu")
    }

    @Test
    fun applyUpdate_shouldSkipWriteWhenNameAlreadyMatches() {
        val dishId = 7L
        `when`(dishRepository.findNameByIdForUpdate(dishId)).thenReturn("东坡肉")

        assertEquals(
            dishId,
            handler.apply(ModerationOperation.UPDATE, dishId, 1L, Instant.EPOCH, payload)
        )

        verify(dishRepository, never()).updateNameById(anyLong(), anyString())
    }
}
