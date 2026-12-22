package com.rubp.whattoeat.server.feature.invitation.data;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface InvitationRepository extends JpaRepository<InvitationEntry, Long> {

    @Query("""
            select invitation.id from InvitationEntry invitation
            where invitation.code = :code
              and invitation.expiresAt > :now
            """)
    Optional<Long> findValidIdByCode(@Param("code") byte[] code, @Param("now") Instant now);

    @Modifying
    @Query("""
            delete from InvitationEntry invitation
            where invitation.id = :id
              and invitation.expiresAt > :now
            """)
    int deleteValidById(@Param("id") long id, @Param("now") Instant now);

    @Modifying
    @Query("""
            delete from InvitationEntry invitation
            where invitation.expiresAt <= :now
            """)
    int deleteExpiredInvitations(@Param("now") Instant now);
}
