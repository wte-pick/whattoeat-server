package com.rubp.whattoeat.server.feature.audit.data

import com.rubp.whattoeat.server.feature.audit.domain.AuditOperation
import com.rubp.whattoeat.server.feature.audit.domain.AuditResourceType
import com.rubp.whattoeat.server.testsupport.MySqlContainerConfig
import com.rubp.whattoeat.server.testsupport.PostgresContainerConfig
import com.rubp.whattoeat.server.testsupport.persistAccount
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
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
abstract class AdminAuditLogRepositoryTest {

    @Autowired
    private lateinit var entityManager: TestEntityManager

    @Autowired
    private lateinit var adminAuditLogRepository: AdminAuditLogRepository

    @Test
    fun saveAndFindPage_shouldRoundTripJsonSummaryArgsAndFilterAndOrderByCreatedAtDescThenIdDesc() {
        val adminId = entityManager.persistAccount("admin", ByteArray(32) { 1 })
        val t1 = Instant.parse("2026-01-01T00:00:00Z")
        val t2 = Instant.parse("2026-01-01T00:01:00Z")

        val entry1 = entityManager.persist(
            AdminAuditLogEntry(
                adminId = adminId,
                resourceType = AuditResourceType.STALL,
                resourceId = 10L,
                operation = AuditOperation.CREATE,
                summaryKey = "audit.stall.create",
                summaryArgs = listOf("黄焖鸡", "一楼", "1"),
                createdAt = t1
            )
        )
        val entry2 = entityManager.persist(
            AdminAuditLogEntry(
                adminId = adminId,
                resourceType = AuditResourceType.STALL,
                resourceId = 10L,
                operation = AuditOperation.UPDATE,
                summaryKey = "audit.stall.activate",
                summaryArgs = emptyList(),
                createdAt = t2
            )
        )
        val entry3 = entityManager.persist(
            AdminAuditLogEntry(
                adminId = adminId,
                resourceType = AuditResourceType.INVITATION,
                resourceId = null,
                operation = AuditOperation.CREATE,
                summaryKey = "audit.invitation.create",
                summaryArgs = listOf("1", "abcd****"),
                createdAt = t2
            )
        )
        entityManager.flush()
        assertTrue(entry1.id < entry2.id && entry2.id < entry3.id)
        entityManager.clear()

        val allEntries = adminAuditLogRepository.findPage(null, null, 10, 0)
        assertEquals(listOf(entry3.id, entry2.id, entry1.id), allEntries.map { it.id })
        assertEquals(3L, adminAuditLogRepository.countAll(null, null))

        val loaded3 = allEntries[0]
        assertEquals(adminId, loaded3.adminId)
        assertEquals(AuditResourceType.INVITATION, loaded3.resourceType)
        assertNull(loaded3.resourceId)
        assertEquals(AuditOperation.CREATE, loaded3.operation)
        assertEquals("audit.invitation.create", loaded3.summaryKey)
        assertEquals(listOf("1", "abcd****"), loaded3.summaryArgs)
        assertEquals(t2, loaded3.createdAt)

        val loaded2 = allEntries[1]
        assertEquals(adminId, loaded2.adminId)
        assertEquals(AuditResourceType.STALL, loaded2.resourceType)
        assertEquals(10L, loaded2.resourceId)
        assertEquals(AuditOperation.UPDATE, loaded2.operation)
        assertEquals("audit.stall.activate", loaded2.summaryKey)
        assertEquals(emptyList<String>(), loaded2.summaryArgs)
        assertEquals(t2, loaded2.createdAt)

        val loaded1 = allEntries[2]
        assertEquals(adminId, loaded1.adminId)
        assertEquals(AuditResourceType.STALL, loaded1.resourceType)
        assertEquals(10L, loaded1.resourceId)
        assertEquals(AuditOperation.CREATE, loaded1.operation)
        assertEquals("audit.stall.create", loaded1.summaryKey)
        assertEquals(listOf("黄焖鸡", "一楼", "1"), loaded1.summaryArgs)
        assertEquals(t1, loaded1.createdAt)

        val filteredEntries = adminAuditLogRepository.findPage(AuditResourceType.STALL, AuditOperation.UPDATE, 10, 0)
        assertEquals(listOf(entry2.id), filteredEntries.map { it.id })
        assertEquals(emptyList<String>(), filteredEntries.single().summaryArgs)
        assertEquals(1L, adminAuditLogRepository.countAll(AuditOperation.UPDATE, AuditResourceType.STALL))

        val pagedEntries = adminAuditLogRepository.findPage(null, null, 1, 1)
        assertEquals(listOf(entry2.id), pagedEntries.map { it.id })
    }
}

@Import(MySqlContainerConfig::class)
class MySqlAdminAuditLogRepositoryTest : AdminAuditLogRepositoryTest()

@Import(PostgresContainerConfig::class)
class PostgresAdminAuditLogRepositoryTest : AdminAuditLogRepositoryTest()
