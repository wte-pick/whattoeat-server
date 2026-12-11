package com.rubp.whattoeat.server.feature.moderation.service;

import com.rubp.whattoeat.server.feature.account.data.AccountEntry;
import com.rubp.whattoeat.server.feature.account.data.AccountRepository;
import com.rubp.whattoeat.server.feature.account.domain.AccountStatus;
import com.rubp.whattoeat.server.feature.account.domain.Role;
import com.rubp.whattoeat.server.feature.dish.domain.DishModerationPayload;
import com.rubp.whattoeat.server.feature.moderation.data.ModerationEntry;
import com.rubp.whattoeat.server.feature.moderation.data.ModerationRepository;
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation;
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType;
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationStatus;
import com.rubp.whattoeat.server.feature.moderation.exception.ModerationNotFoundException;
import com.rubp.whattoeat.server.feature.moderation.exception.ModerationNotPendingException;
import com.rubp.whattoeat.server.feature.moderation.model.ModerationResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class ModerationServiceTest {

    private static final String DISH_PAYLOAD = "{\"name\":\"红烧肉\",\"stallId\":12}";

    private final ModerationRepository moderationRepository = mock(ModerationRepository.class);
    private final AccountRepository accountRepository = mock(AccountRepository.class);
    private final ModerationDismissHandler dismissHandler = mockDismissHandler();
    private final JsonMapper jsonMapper = JsonMapper.builder().findAndAddModules().build();
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-30T04:00:00Z"), ZoneOffset.UTC);
    private final ModerationService moderationService =
            new ModerationService(moderationRepository, accountRepository, jsonMapper, clock, List.of(dismissHandler));

    @Test
    public void submitModeration_shouldPersistPendingEntryAndReturnResponse() {
        long submitterId = 123L;
        AccountEntry submitter = new AccountEntry(
                "alice",
                "hash",
                new byte[32],
                new byte[32],
                Role.USER,
                AccountStatus.ACTIVE,
                Instant.parse("2026-11-30T00:00:00Z")
        );
        ReflectionTestUtils.setField(submitter, "id", submitterId);
        when(accountRepository.getReferenceById(submitterId)).thenReturn(submitter);
        when(moderationRepository.save(any(ModerationEntry.class))).thenAnswer(invocation -> {
            ModerationEntry entry = invocation.getArgument(0);
            entry.setId(55L);
            return entry;
        });

        ModerationResponse response = moderationService.submitModeration(
                submitterId,
                ModerationOperation.CREATE,
                ModerationResourceType.DISH,
                new DishModerationPayload("红烧肉", 12L),
                null
        );

        ArgumentCaptor<ModerationEntry> entryCaptor = ArgumentCaptor.forClass(ModerationEntry.class);
        verify(moderationRepository).save(entryCaptor.capture());
        ModerationEntry savedEntry = entryCaptor.getValue();

        assertEquals(ModerationStatus.PENDING, savedEntry.getStatus());
        assertEquals(ModerationOperation.CREATE, savedEntry.getOperation());
        assertEquals(ModerationResourceType.DISH, savedEntry.getResourceType());
        assertNull(savedEntry.getResourceId());
        assertSame(submitter, savedEntry.getSubmitter());
        assertNull(savedEntry.getModerator());
        assertNull(savedEntry.getRejectReason());
        assertEquals(Instant.now(clock), savedEntry.getCreatedAt());
        assertNull(savedEntry.getModeratedAt());

        JsonNode persistedPayload = jsonMapper.readTree(savedEntry.getPayload());
        assertEquals("红烧肉", persistedPayload.get("name").asString());
        assertEquals(12L, persistedPayload.get("stallId").asLong());

        assertEquals(55L, response.getId());
        assertEquals(ModerationStatus.PENDING, response.getStatus());
        assertEquals(ModerationOperation.CREATE, response.getOperation());
        assertEquals(ModerationResourceType.DISH, response.getResourceType());
        assertNull(response.getResourceId());
        assertEquals("红烧肉", response.getPayload().get("name").asString());
        assertEquals(12L, response.getPayload().get("stallId").asLong());
        assertNull(response.getRejectReason());
        assertEquals(Instant.now(clock), response.getCreatedAt());
        assertNull(response.getModeratedAt());
    }

    @Test
    public void submitModeration_shouldPersistAndReturnProvidedCreatedAt() {
        long submitterId = 123L;
        Instant createdAt = Instant.parse("2026-11-29T15:59:59.999Z");
        when(accountRepository.getReferenceById(submitterId)).thenReturn(mock(AccountEntry.class));
        when(moderationRepository.save(any(ModerationEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ModerationResponse response = moderationService.submitModeration(
                submitterId,
                ModerationOperation.CREATE,
                ModerationResourceType.DISH,
                new DishModerationPayload("红烧肉", 12L),
                null,
                createdAt
        );

        ArgumentCaptor<ModerationEntry> entryCaptor = ArgumentCaptor.forClass(ModerationEntry.class);
        verify(moderationRepository).save(entryCaptor.capture());
        assertEquals(createdAt, entryCaptor.getValue().getCreatedAt());
        assertEquals(createdAt, response.getCreatedAt());
    }

    @Test
    public void submitModeration_shouldRejectResourceIdWhenCreate() {
        assertThrows(
                IllegalArgumentException.class,
                () -> moderationService.submitModeration(
                        123L,
                        ModerationOperation.CREATE,
                        ModerationResourceType.DISH,
                        new DishModerationPayload("红烧肉", 12L),
                        1L
                )
        );

        verifyNoInteractions(accountRepository, moderationRepository);
    }

    @Test
    public void submitModeration_shouldRequireResourceIdWhenUpdate() {
        assertThrows(
                IllegalArgumentException.class,
                () -> moderationService.submitModeration(
                        123L,
                        ModerationOperation.UPDATE,
                        ModerationResourceType.DISH,
                        new DishModerationPayload("红烧肉", 12L),
                        null
                )
        );

        verifyNoInteractions(accountRepository, moderationRepository);
    }

    @Test
    public void cancelModeration_shouldRejectMissingModeration() {
        assertThrows(
                ModerationNotFoundException.class,
                () -> moderationService.cancelModeration(123L, 55L)
        );

        verify(moderationRepository, never()).deleteById(anyLong());
        verify(dismissHandler, never()).onDismissed(anyLong(), any(), any());
    }

    @Test
    public void cancelModeration_shouldRejectAnotherSubmittersModeration() {
        long moderationId = 55L;
        stubModeration(moderationId, 456L, ModerationStatus.PENDING);

        assertThrows(
                ModerationNotFoundException.class,
                () -> moderationService.cancelModeration(123L, moderationId)
        );

        verify(moderationRepository, never()).deleteById(anyLong());
        verify(dismissHandler, never()).onDismissed(anyLong(), any(), any());
    }

    @ParameterizedTest
    @EnumSource(value = ModerationStatus.class, names = {"APPROVED", "REJECTED"})
    public void cancelModeration_shouldRejectProcessedModeration(ModerationStatus status) {
        long submitterId = 123L;
        long moderationId = 55L;
        stubModeration(moderationId, submitterId, status);

        assertThrows(
                ModerationNotPendingException.class,
                () -> moderationService.cancelModeration(submitterId, moderationId)
        );

        verify(moderationRepository, never()).deleteById(anyLong());
        verify(dismissHandler, never()).onDismissed(anyLong(), any(), any());
    }

    @Test
    public void cancelModeration_shouldDeleteOwnPendingModeration() {
        long submitterId = 123L;
        long moderationId = 55L;
        stubModeration(moderationId, submitterId, ModerationStatus.PENDING);

        moderationService.cancelModeration(submitterId, moderationId);

        InOrder inOrder = inOrder(moderationRepository, dismissHandler);
        inOrder.verify(moderationRepository).deleteById(moderationId);
        inOrder.verify(dismissHandler).onDismissed(submitterId, Instant.EPOCH, DISH_PAYLOAD);
    }

    private static ModerationDismissHandler mockDismissHandler() {
        ModerationDismissHandler handler = mock(ModerationDismissHandler.class);
        when(handler.getResourceType()).thenReturn(ModerationResourceType.DISH);
        return handler;
    }

    private void stubModeration(long moderationId, long submitterId, ModerationStatus status) {
        AccountEntry submitter = mock(AccountEntry.class);
        when(submitter.getId()).thenReturn(submitterId);

        ModerationEntry moderation = mock(ModerationEntry.class);
        when(moderation.getSubmitter()).thenReturn(submitter);
        when(moderation.getStatus()).thenReturn(status);
        when(moderation.getResourceType()).thenReturn(ModerationResourceType.DISH);
        when(moderation.getCreatedAt()).thenReturn(Instant.EPOCH);
        when(moderation.getPayload()).thenReturn(DISH_PAYLOAD);
        when(moderationRepository.findByIdForUpdate(moderationId)).thenReturn(moderation);
    }
}
