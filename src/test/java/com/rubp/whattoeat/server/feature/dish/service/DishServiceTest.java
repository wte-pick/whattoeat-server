package com.rubp.whattoeat.server.feature.dish.service;

import com.rubp.whattoeat.server.feature.dish.data.DishEntry;
import com.rubp.whattoeat.server.feature.dish.data.DishRepository;
import com.rubp.whattoeat.server.feature.dish.domain.DishModerationPayload;
import com.rubp.whattoeat.server.feature.dish.exception.DishAlreadyExistsException;
import com.rubp.whattoeat.server.feature.dish.model.DishRequest;
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationDetails;
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation;
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType;
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationStatus;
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
    public void findExistingDishIds_shouldReturnMatchingIdsForStall() {
        long stallId = 12L;
        List<Long> dishIds = List.of(7L, 8L);
        when(dishRepository.findIdsByStallIdAndIdIn(stallId, dishIds)).thenReturn(List.of(7L));

        assertEquals(List.of(7L), dishService.findExistingDishIds(stallId, dishIds));
    }

    @Test
    public void findExistingDishNames_shouldReturnOnlyMatchingNames() {
        long stallId = 12L;
        List<String> names = List.of("红烧肉", "米饭");
        DishEntry dish = new DishEntry(7L, "红烧肉", stallId);
        when(dishRepository.findByStallIdAndNormalizedNameIn(stallId, names)).thenReturn(List.of(dish));

        assertEquals(Set.of("红烧肉"), dishService.findExistingDishNames(stallId, names));
    }

    @Test
    public void findExistingDishNames_shouldMatchCaseInsensitivelyAndReturnRequestSpelling() {
        long stallId = 12L;
        List<String> names = List.of("banana", "apple");
        DishEntry dish = new DishEntry(7L, "Banana", stallId);
        when(dishRepository.findByStallIdAndNormalizedNameIn(stallId, List.of("banana", "apple")))
                .thenReturn(List.of(dish));

        assertEquals(Set.of("banana"), dishService.findExistingDishNames(stallId, names));
    }

    @Test
    public void dishLookups_shouldSkipRepositoryWhenInputsAreEmpty() {
        assertTrue(dishService.findExistingDishIds(12L, List.of()).isEmpty());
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
        when(dishRepository.findByStallIdAndNormalizedNameIn(stallId, distinctNames)).thenReturn(List.of(existing));
        when(dishRepository.save(any(DishEntry.class))).thenReturn(created);

        List<Long> dishIds = dishService.findOrCreateDishes(stallId, List.of("米饭", "红烧肉", "米饭", "红烧肉"));

        assertEquals(List.of(created.getId(), existing.getId()), dishIds);
        ArgumentCaptor<DishEntry> captor = ArgumentCaptor.forClass(DishEntry.class);
        InOrder inOrder = inOrder(dishRepository);
        inOrder.verify(dishRepository).findByStallIdAndNormalizedNameIn(stallId, distinctNames);
        inOrder.verify(dishRepository).save(captor.capture());
        verifyNoMoreInteractions(dishRepository);
        assertEquals("米饭", captor.getValue().getName());
        assertEquals("米饭", captor.getValue().getNormalizedName());
        assertEquals(stallId, captor.getValue().getStallId());
    }

    @Test
    public void findOrCreateDishes_shouldDeduplicateAndMatchCaseInsensitively() {
        long stallId = 12L;
        DishEntry existing = new DishEntry(7L, "banana", stallId);
        DishEntry created = new DishEntry(8L, "Rice", stallId);
        when(dishRepository.findByStallIdAndNormalizedNameIn(stallId, List.of("rice", "banana")))
                .thenReturn(List.of(existing));
        when(dishRepository.save(any(DishEntry.class))).thenReturn(created);

        List<Long> dishIds = dishService.findOrCreateDishes(stallId, List.of("Rice", "Banana", "rice", "BANANA"));

        assertEquals(List.of(created.getId(), existing.getId()), dishIds);
        ArgumentCaptor<DishEntry> captor = ArgumentCaptor.forClass(DishEntry.class);
        InOrder inOrder = inOrder(dishRepository);
        inOrder.verify(dishRepository).findByStallIdAndNormalizedNameIn(stallId, List.of("rice", "banana"));
        inOrder.verify(dishRepository).save(captor.capture());
        verifyNoMoreInteractions(dishRepository);
        assertEquals("Rice", captor.getValue().getName());
        assertEquals("rice", captor.getValue().getNormalizedName());
        assertEquals(stallId, captor.getValue().getStallId());
    }

    @Test
    public void submitDish_shouldValidateStallAndNameThenDelegateToModerationService() {
        long submitterId = 123L;
        long stallId = 12L;
        DishRequest request = new DishRequest("  红烧肉  ");
        DishModerationPayload expectedPayload = new DishModerationPayload("红烧肉", stallId);
        JsonNode payloadNode = jsonMapper.valueToTree(expectedPayload);
        ModerationDetails expected = new ModerationDetails(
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

        when(dishRepository.existsByStallIdAndNormalizedName(stallId, "红烧肉")).thenReturn(false);
        when(moderationService.submitModeration(
                submitterId,
                ModerationOperation.CREATE,
                ModerationResourceType.DISH,
                expectedPayload,
                null
        )).thenReturn(expected);

        ModerationDetails actual = dishService.submitDish(submitterId, stallId, request);

        assertSame(expected, actual);
        InOrder inOrder = inOrder(stallService, dishRepository, moderationService);
        inOrder.verify(stallService).requireActiveStall(stallId);
        inOrder.verify(dishRepository).existsByStallIdAndNormalizedName(stallId, "红烧肉");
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
    public void submitDish_shouldCheckNormalizedNameAndKeepDisplayNameInPayload() {
        long submitterId = 123L;
        long stallId = 12L;
        DishRequest request = new DishRequest("  Banana  ");
        DishModerationPayload expectedPayload = new DishModerationPayload("Banana", stallId);
        ModerationDetails expected = new ModerationDetails(
                56L,
                ModerationStatus.PENDING,
                ModerationOperation.CREATE,
                ModerationResourceType.DISH,
                null,
                jsonMapper.valueToTree(expectedPayload),
                null,
                Instant.parse("2026-11-30T04:00:00Z"),
                null
        );

        when(dishRepository.existsByStallIdAndNormalizedName(stallId, "banana")).thenReturn(false);
        when(moderationService.submitModeration(
                submitterId,
                ModerationOperation.CREATE,
                ModerationResourceType.DISH,
                expectedPayload,
                null
        )).thenReturn(expected);

        ModerationDetails actual = dishService.submitDish(submitterId, stallId, request);

        assertSame(expected, actual);
        verify(stallService).requireActiveStall(stallId);
        verify(dishRepository).existsByStallIdAndNormalizedName(stallId, "banana");
        verify(moderationService).submitModeration(
                submitterId,
                ModerationOperation.CREATE,
                ModerationResourceType.DISH,
                expectedPayload,
                null
        );
    }

    @Test
    public void submitDish_shouldThrowWhenDishNameAlreadyExists() {
        when(dishRepository.existsByStallIdAndNormalizedName(12L, "红烧肉")).thenReturn(true);

        assertThrows(
                DishAlreadyExistsException.class,
                () -> dishService.submitDish(123L, 12L, new DishRequest("红烧肉"))
        );

        verify(stallService).requireActiveStall(12L);
        verify(dishRepository).existsByStallIdAndNormalizedName(12L, "红烧肉");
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
        when(dishRepository.findIdByStallIdAndNormalizedName(stallId, "mapo tofu")).thenReturn(dishId);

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

    @Test
    public void submitDishRename_shouldThrowWhenNormalizedNameMatchesAnotherDish() {
        long dishId = 7L;
        long stallId = 12L;
        when(dishRepository.findById(dishId)).thenReturn(Optional.of(new DishEntry(dishId, "Apple", stallId)));
        when(dishRepository.findIdByStallIdAndNormalizedName(stallId, "banana")).thenReturn(8L);

        assertThrows(
                DishAlreadyExistsException.class,
                () -> dishService.submitDishRename(123L, dishId, new DishRequest("  bAnAnA  "))
        );

        verify(stallService).requireActiveStall(stallId);
        verify(dishRepository).findIdByStallIdAndNormalizedName(stallId, "banana");
        verifyNoInteractions(moderationService);
    }
}
