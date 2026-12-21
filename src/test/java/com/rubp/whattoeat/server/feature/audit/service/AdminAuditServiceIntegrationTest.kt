package com.rubp.whattoeat.server.feature.audit.service

import com.rubp.whattoeat.server.core.config.I18nConfig
import com.rubp.whattoeat.server.feature.account.domain.Role
import com.rubp.whattoeat.server.feature.account.service.AccountService
import com.rubp.whattoeat.server.feature.audit.data.AdminAuditLogEntry
import com.rubp.whattoeat.server.feature.audit.data.AdminAuditLogRepository
import com.rubp.whattoeat.server.feature.audit.domain.AuditOperation
import com.rubp.whattoeat.server.feature.audit.domain.AuditResourceType
import com.rubp.whattoeat.server.testsupport.MySqlContainerConfig
import com.rubp.whattoeat.server.testsupport.PostgresContainerConfig
import com.rubp.whattoeat.server.testsupport.RepositoryIntegrationTest
import com.rubp.whattoeat.server.testsupport.deleteAccount
import com.rubp.whattoeat.server.testsupport.persistAccount
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.context.annotation.Import
import org.springframework.security.authentication.TestingAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.transaction.TestTransaction

@RepositoryIntegrationTest
@Import(AdminAuditService::class, I18nConfig::class)
@MockitoBean(types = [AccountService::class])
@ExtendWith(OutputCaptureExtension::class)
abstract class AdminAuditServiceIntegrationTest {
    @Autowired
    private lateinit var entityManager: TestEntityManager

    @Autowired
    private lateinit var repository: AdminAuditLogRepository

    @Autowired
    private lateinit var service: AdminAuditService

    @AfterEach
    fun clearAuthentication() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun record_shouldPersistAndLogOnceAfterCommit(output: CapturedOutput) {
        val entry = recordStallDeletion(output)

        TestTransaction.flagForCommit()
        TestTransaction.end()

        TestTransaction.start()
        try {
            assertTrue(repository.existsById(entry.id))
            val message = "Admin audit recorded: id=${entry.id}, adminId=${entry.adminId},"
            assertEquals(1, output.all.lineSequence().count { message in it })
        } finally {
            repository.deleteById(entry.id)
            entityManager.deleteAccount(entry.adminId)
            TestTransaction.flagForCommit()
        }
    }

    @Test
    fun record_shouldLeaveNoEntryOrSuccessLogAfterRollback(output: CapturedOutput) {
        val entry = recordStallDeletion(output)

        TestTransaction.flagForRollback()
        TestTransaction.end()

        TestTransaction.start()
        assertFalse(repository.existsById(entry.id))
        assertFalse(output.all.contains("Admin audit recorded:"))
    }

    private fun recordStallDeletion(output: CapturedOutput): AdminAuditLogEntry {
        val adminId = entityManager.persistAccount("admin", ByteArray(32) { 1 }, Role.ADMIN)
        entityManager.flush()
        SecurityContextHolder.getContext().authentication =
            TestingAuthenticationToken(adminId.toString(), null, "ROLE_ADMIN")

        service.record(AuditOperation.DELETE, AuditResourceType.STALL, 12L, "audit.stall.delete", 12L)
        entityManager.flush()
        entityManager.clear()

        val entry = repository.findAll().single { it.adminId == adminId }
        assertFalse(output.all.contains("Admin audit recorded:"))
        return entry
    }
}

@Import(MySqlContainerConfig::class)
class MySqlAdminAuditServiceIntegrationTest : AdminAuditServiceIntegrationTest()

@Import(PostgresContainerConfig::class)
class PostgresAdminAuditServiceIntegrationTest : AdminAuditServiceIntegrationTest()
