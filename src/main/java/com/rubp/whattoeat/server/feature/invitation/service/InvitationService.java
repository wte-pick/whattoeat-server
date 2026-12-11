package com.rubp.whattoeat.server.feature.invitation.service;

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec;
import com.rubp.whattoeat.server.feature.invitation.data.InvitationRepository;
import com.rubp.whattoeat.server.feature.invitation.exception.InvalidInvitationCodeException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class InvitationService {

    private final InvitationRepository invitationRepository;
    private final Clock clock;

    public InvitationService(InvitationRepository invitationRepository, Clock clock) {
        this.invitationRepository = invitationRepository;
        this.clock = clock;
    }

    public long requireValidInvitationId(String invitationCode) {
        byte[] code;
        try {
            code = Base64UrlCodec.decode(invitationCode);
        } catch (IllegalArgumentException exception) {
            throw new InvalidInvitationCodeException();
        }
        return invitationRepository.findValidIdByCode(code, Instant.now(clock))
                .orElseThrow(InvalidInvitationCodeException::new);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public boolean consumeInvitation(long invitationId) {
        return invitationRepository.deleteValidById(invitationId, Instant.now(clock)) == 1;
    }
}
