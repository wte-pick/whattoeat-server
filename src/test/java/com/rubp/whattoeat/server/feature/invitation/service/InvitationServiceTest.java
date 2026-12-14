package com.rubp.whattoeat.server.feature.invitation.service;

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec;
import com.rubp.whattoeat.server.feature.invitation.data.InvitationRepository;
import com.rubp.whattoeat.server.feature.invitation.exception.InvalidInvitationCodeException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

public class InvitationServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final long INVITATION_ID = 456L;
    private static final String INVITATION_CODE = "ABCDEfGHIjkLMNoPQRST0w";

    private final InvitationRepository invitationRepository = mock(InvitationRepository.class);
    private final InvitationService service =
            new InvitationService(invitationRepository, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    public void requireValidInvitationId_shouldReturnIdForValidCode() {
        byte[] code = Base64UrlCodec.decode(INVITATION_CODE);
        when(invitationRepository.findValidIdByCode(code, NOW)).thenReturn(Optional.of(INVITATION_ID));

        assertEquals(INVITATION_ID, service.requireValidInvitationId(INVITATION_CODE));
    }

    @Test
    public void requireValidInvitationId_shouldRejectMalformedCodeBeforeLookup() {
        assertThrows(InvalidInvitationCodeException.class, () -> service.requireValidInvitationId("invalid!"));

        verifyNoInteractions(invitationRepository);
    }

    @Test
    public void requireValidInvitationId_shouldRejectUnavailableInvitation() {
        byte[] code = Base64UrlCodec.decode(INVITATION_CODE);
        when(invitationRepository.findValidIdByCode(code, NOW)).thenReturn(Optional.empty());

        assertThrows(InvalidInvitationCodeException.class, () -> service.requireValidInvitationId(INVITATION_CODE));

        verify(invitationRepository).findValidIdByCode(code, NOW);
    }

    @ParameterizedTest
    @CsvSource({"1, true", "0, false"})
    public void consumeInvitation_shouldReturnWhetherInvitationWasDeleted(int deletedRows, boolean expected) {
        when(invitationRepository.deleteValidById(INVITATION_ID, NOW)).thenReturn(deletedRows);

        assertEquals(expected, service.consumeInvitation(INVITATION_ID));

        verify(invitationRepository).deleteValidById(INVITATION_ID, NOW);
    }
}
