package com.rubp.whattoeat.server.feature.auth.data;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface EmailRegistrationSessionRepository extends JpaRepository<EmailRegistrationSessionEntry, byte[]> {

    @Modifying
    @Query("""
            delete from EmailRegistrationSessionEntry session
            where session.expiresAt <= :now
            """)
    int deleteExpired(@Param("now") Instant now);
}
