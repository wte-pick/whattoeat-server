package com.rubp.whattoeat.server.testsupport

import com.rubp.whattoeat.server.feature.invitation.data.InvitationEntry
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import java.time.Instant

fun TestEntityManager.persistInvitation(
    code: ByteArray = ByteArray(16) { 1 },
    expiresAt: Instant = Instant.parse("2026-01-02T00:00:00Z")
): Long {
    val entry = persistAndFlush(InvitationEntry(code, expiresAt))
    return entry.id
}
