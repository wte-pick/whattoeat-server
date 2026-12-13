package com.rubp.whattoeat.server.feature.dish.service;

import com.rubp.whattoeat.server.feature.dish.data.DishEntry;
import com.rubp.whattoeat.server.feature.dish.data.DishRepository;
import com.rubp.whattoeat.server.feature.dish.domain.DishModerationPayload;
import com.rubp.whattoeat.server.feature.dish.exception.DishAlreadyExistsException;
import com.rubp.whattoeat.server.feature.dish.model.DishRequest;
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation;
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType;
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationStatus;
import com.rubp.whattoeat.server.feature.moderation.model.ModerationResponse;
import com.rubp.whattoeat.server.feature.moderation.service.ModerationService;
import com.rubp.whattoeat.server.feature.stall.exception.StallNotFoundException;
import com.rubp.whattoeat.server.feature.stall.service.StallService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

public class DishServiceTest {

    private final DishRepository dishRepository = mock(DishRepository.class);
    private final StallService stallService = mock(StallService.class);
    private final ModerationService moderationService = mock(ModerationService.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().findAndAddModules().build();
    private final DishService dishService = new DishService(dishRepository, stallService, moderationService);

    @Test
    public void findDishesByIds_shouldReturnDishesForStallAndIds() {
        long stallId = 12L;
        List<Long> dishIds = List.of(7L, 8L);
        DishEntry dish = new DishEntry(7L, "红烧肉", stallId);
        when(dishRepository.findByStallIdAndIdIn(stallId, dishIds)).thenReturn(List.of(dish));

        assertEquals(List.of(dish), dishService.findDishesByIds(stallId, dishIds));
    }

    @Test
    public void findExistingDishNames_shouldReturnOnlyMatchingNames() {
        long stallId = 12L;
        List<String> names = List.of("红烧肉", "米饭");
        DishEntry dish = new DishEntry(7L, "红烧肉", stallId);
        when(dishRepository.findByStallIdAndNameIn(stallId, names)).thenReturn(List.of(dish));

        assertEquals(Set.of("红烧肉"), dishService.findExistingDishNames(stallId, names));
    }

    @Test
    public void dishLookups_shouldSkipRepositoryWhenInputsAreEmpty() {
        assertTrue(dishService.findDishesByIds(12L, List.of()).isEmpty());
        assertTrue(dishService.findExistingDishNames(12L, List.of()).isEmpty());
        assertTrue(dishService.findOrCreateDishes(12L, List.of()).isEmpty());

        verifyNoInteractions(dishRepository);
    }

    @Test
    public void findOrCreateDishes_shouldReuseExistingDishesAndSaveOnlyMissingNamesInInputOrder() {
        long stallId = 12L;
        DishEntry existing = new DishEntry(7L, "红烧肉", stallId);
        DishEntry created = new DishEntry(8L, "米饭", stallId);
        List<String> distinctNames = List.of("米饭", "红烧肉");
        when(dishRepository.findByStallIdAndNameIn(stallId, distinctNames)).thenReturn(List.of(existing));
        when(dishRepository.save(any(DishEntry.class))).thenReturn(created);

        List<DishEntry> dishes = dishService.findOrCreateDishes(stallId, List.of("米饭", "红烧肉", "米饭", "红烧肉"));

        assertEquals(List.of(created, existing), dishes);
        ArgumentCaptor<DishEntry> captor = ArgumentCaptor.forClass(DishEntry.class);
        InOrder inOrder = inOrder(dishRepository);
        inOrder.verify(dishRepository).findByStallIdAndNameIn(stallId, distinctNames);
        inOrder.verify(dishRepository).save(captor.capture());
        verifyNoMoreInteractions(dishRepository);
        assertEquals("米饭", captor.getValue().getName());
        assertEquals(stallId, captor.getValue().getStallId());
    }

    @Test
    public void submitDish_shouldValidateStallAndNameThenDelegateToModerationService() {
        long submitterId = 123L;
        long stallId = 12L;
        DishRequest request = new DishRequest("  红烧肉  ");
        DishModerationPayload expectedPayload = new DishModerationPayload("红烧肉", stallId);
        JsonNode payloadNode = jsonMapper.valueToTree(expectedPayload);
        ModerationResponse expected = new ModerationResponse(
                55L,
                ModerationStatus.PENDING,
                ModerationOperation.CREATE,
                ModerationResourceType.DISH,
                null,
                payloadNode,
                null,
                Instant.parse("2026-11-30T04:00:00Z"),
                null
        );

        when(dishRepository.existsByStallIdAndName(stallId, "红烧肉")).thenReturn(false);
        when(moderationService.submitModeration(
                submitterId,
                ModerationOperation.CREATE,
                ModerationResourceType.DISH,
                expectedPayload,
                null
        )).thenReturn(expected);

        ModerationResponse actual = dishService.submitDish(submitterId, stallId, request);

        assertSame(expected, actual);
        InOrder inOrder = inOrder(stallService, dishRepository, moderationService);
        inOrder.verify(stallService).requireActiveStall(stallId);
        inOrder.verify(dishRepository).existsByStallIdAndName(stallId, "红烧肉");
        inOrder.verify(moderationService).submitModeration(
                submitterId,
                ModerationOperation.CREATE,
                ModerationResourceType.DISH,
                expectedPayload,
                null
        );
        verifyNoMoreInteractions(stallService, dishRepository, moderationService);
    }

    @Test
    public void submitDish_shouldThrowWhenStallUnavailable() {
        doThrow(new StallNotFoundException()).when(stallService).requireActiveStall(12L);

        assertThrows(
                StallNotFoundException.class,
                () -> dishService.submitDish(123L, 12L, new DishRequest("红烧肉"))
        );

        verify(stallService).requireActiveStall(12L);
        verifyNoInteractions(dishRepository, moderationService);
    }

    @Test
    public void submitDish_shouldThrowWhenDishNameAlreadyExists() {
        when(dishRepository.existsByStallIdAndName(12L, "红烧肉")).thenReturn(true);

        assertThrows(
                DishAlreadyExistsException.class,
                () -> dishService.submitDish(123L, 12L, new DishRequest("红烧肉"))
        );

        verify(stallService).requireActiveStall(12L);
        verify(dishRepository).existsByStallIdAndName(12L, "红烧肉");
        verifyNoInteractions(moderationService);
    }

    @Test
    public void submitDishRename_shouldRejectInactiveStallBeforeCheckingName() {
        when(dishRepository.findById(7L)).thenReturn(Optional.of(new DishEntry(7L, "红烧肉", 12L)));
        doThrow(new StallNotFoundException()).when(stallService).requireActiveStall(12L);

        assertThrows(StallNotFoundException.class,
                () -> dishService.submitDishRename(123L, 7L, new DishRequest("红烧肉")));

        verifyNoInteractions(moderationService);
    }

    @Test
    public void submitDishRename_shouldSubmitNewNameWithStallAndDishIds() {
        long dishId = 7L;
        long stallId = 12L;
        when(dishRepository.findById(dishId)).thenReturn(Optional.of(new DishEntry(dishId, "Mapo tofu", stallId)));
        when(dishRepository.findIdByStallIdAndName(stallId, "Mapo Tofu")).thenReturn(dishId);

        dishService.submitDishRename(123L, dishId, new DishRequest("  Mapo Tofu  "));

        verify(stallService).requireActiveStall(stallId);
        verify(moderationService).submitModeration(
                123L,
                ModerationOperation.UPDATE,
                ModerationResourceType.DISH,
                new DishModerationPayload("Mapo Tofu", stallId),
                dishId
        );
    }
}
