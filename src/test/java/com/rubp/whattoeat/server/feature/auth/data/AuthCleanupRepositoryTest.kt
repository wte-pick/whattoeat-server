package com.rubp.whattoeat.server.feature.auth.data

import com.rubp.whattoeat.server.testsupport.MySqlContainerConfig
import com.rubp.whattoeat.server.testsupport.PostgresContainerConfig
import com.rubp.whattoeat.server.testsupport.persistAccount
import com.rubp.whattoeat.server.testsupport.persistInvitation
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import java.time.Instant

@Tag("integration")
@DataJpaTest(showSql = false)
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
abstract class AuthCleanupRepositoryTest {

    @Autowired
    private lateinit var entityManager: TestEntityManager

    @Autowired
    private lateinit var refreshTokenRepository: RefreshTokenRepository

    @Autowired
    private lateinit var emailRegistrationSessionRepository: EmailRegistrationSessionRepository

    @Test
    fun refreshTokenDeleteExpired_shouldDeleteEntriesAtOrBeforeNowAndKeepFutureEntries() {
        val accountId = entityManager.persistAccount("refresh_user", ByteArray(32) { 1 })
        val now = Instant.parse("2026-01-01T00:00:00Z")

        val expiredId = entityManager.persistAndGetId(
            RefreshTokenEntry(accountId, "a".repeat(64), now.minusSeconds(1))
        ) as Long
        val boundaryId = entityManager.persistAndGetId(
            RefreshTokenEntry(accountId, "b".repeat(64), now)
        ) as Long
        val futureId = entityManager.persistAndGetId(
            RefreshTokenEntry(accountId, "c".repeat(64), now.plusSeconds(1))
        ) as Long
        entityManager.flush()
        entityManager.clear()

        val deletedCount = refreshTokenRepository.deleteExpired(now)
        entityManager.clear()

        assertEquals(2, deletedCount)
        assertNull(entityManager.find(RefreshTokenEntry::class.java, expiredId))
        assertNull(entityManager.find(RefreshTokenEntry::class.java, boundaryId))
        assertNotNull(entityManager.find(RefreshTokenEntry::class.java, futureId))
    }

    @Test
    fun emailRegistrationSessionDeleteExpired_shouldDeleteEntriesAtOrBeforeNowAndKeepFutureEntries() {
        val invitationId = entityManager.persistInvitation()
        val now = Instant.parse("2026-01-01T00:00:00Z")

        val expiredCode = ByteArray(16) { 1 }
        val boundaryCode = ByteArray(16) { 2 }
        val futureCode = ByteArray(16) { 3 }

        entityManager.persist(
            EmailRegistrationSessionEntry(
                expiredCode,
                invitationId,
                ByteArray(32) { 10 },
                ByteArray(32) { 20 },
                ByteArray(32) { 30 },
                now.minusSeconds(1)
            )
        )
        entityManager.persist(
            EmailRegistrationSessionEntry(
                boundaryCode,
                invitationId,
                ByteArray(32) { 11 },
                ByteArray(32) { 21 },
                ByteArray(32) { 31 },
                now
            )
        )
        entityManager.persist(
            EmailRegistrationSessionEntry(
                futureCode,
                invitationId,
                ByteArray(32) { 12 },
                ByteArray(32) { 22 },
                ByteArray(32) { 32 },
                now.plusSeconds(1)
            )
        )
        entityManager.flush()
        entityManager.clear()

        val deletedCount = emailRegistrationSessionRepository.deleteExpired(now)
        entityManager.clear()

        assertEquals(2, deletedCount)
        assertNull(entityManager.find(EmailRegistrationSessionEntry::class.java, expiredCode))
        assertNull(entityManager.find(EmailRegistrationSessionEntry::class.java, boundaryCode))
        assertNotNull(entityManager.find(EmailRegistrationSessionEntry::class.java, futureCode))
    }
}

@Import(MySqlContainerConfig::class)
class MySqlAuthCleanupRepositoryTest : AuthCleanupRepositoryTest()

@Import(PostgresContainerConfig::class)
class PostgresAuthCleanupRepositoryTest : AuthCleanupRepositoryTest()
