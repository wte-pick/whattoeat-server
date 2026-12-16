package com.rubp.whattoeat.server.feature.moderation.data

import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationStatus
import com.rubp.whattoeat.server.testsupport.MySqlContainerConfig
import com.rubp.whattoeat.server.testsupport.PostgresContainerConfig
import com.rubp.whattoeat.server.testsupport.persistAccount
import org.hibernate.exception.ConstraintViolationException
import org.hibernate.exception.ConstraintViolationException.ConstraintKind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.test.context.ActiveProfiles
import tools.jackson.databind.json.JsonMapper
import java.time.Instant

@Tag("integration")
@DataJpaTest(showSql = false)
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
abstract class ModerationRepositoryTest {

    @Autowired
    private lateinit var entityManager: TestEntityManager

    @Autowired
    private lateinit var moderationRepository: ModerationRepository

    private val jsonMapper = JsonMapper.builder().build()

    @Test
    fun saveAndTransition_shouldRoundTripJsonPayloadAndAllowValidStateTransitions() {
        val submitterId = entityManager.persistAccount("submitter", ByteArray(32) { 1 })
        val moderatorId = entityManager.persistAccount("moderator", ByteArray(32) { 2 })
        val t1 = Instant.parse("2026-01-01T00:00:00Z")
        val t2 = t1.plusSeconds(60)
        val t3 = t1.plusSeconds(120)
        val t4 = t1.plusSeconds(180)
        val t5 = t1.plusSeconds(240)

        val ratingPayload = """{"stallId":12,"score":4.5,"comment":"非常好吃","anonymous":true,"dishIds":[1,2],"newDishes":["青椒肉丝"]}"""
        val createApproved = moderationRepository.saveAndFlush(
            ModerationEntry(
                status = ModerationStatus.PENDING,
                operation = ModerationOperation.CREATE,
                resourceType = ModerationResourceType.RATING,
                resourceId = null,
                payload = ratingPayload,
                submitterId = submitterId,
                createdAt = t1
            )
        )
        val createRejected = moderationRepository.saveAndFlush(
            ModerationEntry(
                status = ModerationStatus.PENDING,
                operation = ModerationOperation.CREATE,
                resourceType = ModerationResourceType.DISH,
                resourceId = null,
                payload = """{"name":"宫保鸡丁","stallId":12}""",
                submitterId = submitterId,
                createdAt = t2
            )
        )
        val updateRejected = moderationRepository.saveAndFlush(
            ModerationEntry(
                status = ModerationStatus.PENDING,
                operation = ModerationOperation.UPDATE,
                resourceType = ModerationResourceType.DISH,
                resourceId = 55L,
                payload = """{"name":"鱼香肉丝","stallId":12}""",
                submitterId = submitterId,
                createdAt = t3
            )
        )
        val updateApproved = moderationRepository.saveAndFlush(
            ModerationEntry(
                status = ModerationStatus.PENDING,
                operation = ModerationOperation.UPDATE,
                resourceType = ModerationResourceType.DISH,
                resourceId = 56L,
                payload = """{"name":"回锅肉","stallId":12}""",
                submitterId = submitterId,
                createdAt = t4
            )
        )
        entityManager.clear()

        val loadedCreateApproved = requireNotNull(moderationRepository.findByIdForUpdate(createApproved.id))
        assertEquals(ModerationStatus.PENDING, loadedCreateApproved.status)
        assertNull(loadedCreateApproved.resourceId)
        assertEquals(jsonMapper.readTree(ratingPayload), jsonMapper.readTree(loadedCreateApproved.payload))

        loadedCreateApproved.status = ModerationStatus.APPROVED
        loadedCreateApproved.resourceId = 99L
        loadedCreateApproved.moderatorId = moderatorId
        loadedCreateApproved.moderatedAt = t2
        entityManager.flush()
        entityManager.clear()

        val reloadedApproved = moderationRepository.findById(createApproved.id).orElseThrow()
        assertEquals(ModerationStatus.APPROVED, reloadedApproved.status)
        assertEquals(99L, reloadedApproved.resourceId)
        assertEquals(moderatorId, reloadedApproved.moderatorId)
        assertEquals(t2, reloadedApproved.moderatedAt)
        assertNull(reloadedApproved.rejectReason)
        assertEquals(jsonMapper.readTree(ratingPayload), jsonMapper.readTree(reloadedApproved.payload))

        val loadedCreateRejected = requireNotNull(moderationRepository.findByIdForUpdate(createRejected.id))
        loadedCreateRejected.status = ModerationStatus.REJECTED
        loadedCreateRejected.rejectReason = "菜品名称不规范"
        loadedCreateRejected.moderatorId = moderatorId
        loadedCreateRejected.moderatedAt = t3

        val loadedUpdateRejected = requireNotNull(moderationRepository.findByIdForUpdate(updateRejected.id))
        loadedUpdateRejected.status = ModerationStatus.REJECTED
        loadedUpdateRejected.rejectReason = null
        loadedUpdateRejected.moderatorId = moderatorId
        loadedUpdateRejected.moderatedAt = t4

        val loadedUpdateApproved = requireNotNull(moderationRepository.findByIdForUpdate(updateApproved.id))
        loadedUpdateApproved.status = ModerationStatus.APPROVED
        loadedUpdateApproved.moderatorId = moderatorId
        loadedUpdateApproved.moderatedAt = t5

        entityManager.flush()
        entityManager.clear()

        val verifiedCreateRejected = moderationRepository.findById(createRejected.id).orElseThrow()
        assertEquals(ModerationStatus.REJECTED, verifiedCreateRejected.status)
        assertNull(verifiedCreateRejected.resourceId)
        assertEquals("菜品名称不规范", verifiedCreateRejected.rejectReason)
        assertEquals(moderatorId, verifiedCreateRejected.moderatorId)
        assertEquals(t3, verifiedCreateRejected.moderatedAt)

        val verifiedUpdateRejected = moderationRepository.findById(updateRejected.id).orElseThrow()
        assertEquals(ModerationStatus.REJECTED, verifiedUpdateRejected.status)
        assertEquals(55L, verifiedUpdateRejected.resourceId)
        assertNull(verifiedUpdateRejected.rejectReason)
        assertEquals(moderatorId, verifiedUpdateRejected.moderatorId)
        assertEquals(t4, verifiedUpdateRejected.moderatedAt)

        val verifiedUpdateApproved = moderationRepository.findById(updateApproved.id).orElseThrow()
        assertEquals(ModerationStatus.APPROVED, verifiedUpdateApproved.status)
        assertEquals(56L, verifiedUpdateApproved.resourceId)
        assertNull(verifiedUpdateApproved.rejectReason)
        assertEquals(moderatorId, verifiedUpdateApproved.moderatorId)
        assertEquals(t5, verifiedUpdateApproved.moderatedAt)

        val filteredPage = moderationRepository.findPage(
            ModerationStatus.APPROVED,
            ModerationResourceType.RATING,
            10,
            0
        )
        assertEquals(listOf(createApproved.id), filteredPage.map { it.id })
        assertEquals(
            listOf(createApproved.id, createRejected.id, updateRejected.id, updateApproved.id),
            moderationRepository.findPage(null, null, 10, 0).map { it.id }
        )
        assertEquals(
            listOf(updateApproved.id, updateRejected.id, createRejected.id, createApproved.id),
            moderationRepository.findAllBySubmitterId(submitterId).map { it.id }
        )
    }

    @Test
    fun saveAndFlush_shouldRejectCreatePendingWithResourceId() {
        val submitterId = entityManager.persistAccount("submitter", ByteArray(32) { 1 })

        assertCheckViolation("ck_moderation_operation_resource_id") {
            moderationRepository.saveAndFlush(
                ModerationEntry(
                    status = ModerationStatus.PENDING,
                    operation = ModerationOperation.CREATE,
                    resourceType = ModerationResourceType.DISH,
                    resourceId = 1L,
                    payload = """{"name":"米饭","stallId":1}""",
                    submitterId = submitterId,
                    createdAt = Instant.parse("2026-01-01T00:00:00Z")
                )
            )
        }
    }

    @Test
    fun saveAndFlush_shouldRejectUpdatePendingWithoutResourceId() {
        val submitterId = entityManager.persistAccount("submitter", ByteArray(32) { 1 })

        assertCheckViolation("ck_moderation_operation_resource_id") {
            moderationRepository.saveAndFlush(
                ModerationEntry(
                    status = ModerationStatus.PENDING,
                    operation = ModerationOperation.UPDATE,
                    resourceType = ModerationResourceType.DISH,
                    resourceId = null,
                    payload = """{"name":"米饭","stallId":1}""",
                    submitterId = submitterId,
                    createdAt = Instant.parse("2026-01-01T00:00:00Z")
                )
            )
        }
    }

    @Test
    fun saveAndFlush_shouldRejectCreateApprovedWithoutResourceId() {
        val submitterId = entityManager.persistAccount("submitter", ByteArray(32) { 1 })
        val moderatorId = entityManager.persistAccount("moderator", ByteArray(32) { 2 })
        val now = Instant.parse("2026-01-01T00:00:00Z")

        assertCheckViolation("ck_moderation_operation_resource_id") {
            moderationRepository.saveAndFlush(
                ModerationEntry(
                    status = ModerationStatus.APPROVED,
                    operation = ModerationOperation.CREATE,
                    resourceType = ModerationResourceType.DISH,
                    resourceId = null,
                    payload = """{"name":"米饭","stallId":1}""",
                    submitterId = submitterId,
                    moderatorId = moderatorId,
                    createdAt = now,
                    moderatedAt = now.plusSeconds(60)
                )
            )
        }
    }

    @Test
    fun saveAndFlush_shouldRejectPendingWithModeratorFields() {
        val submitterId = entityManager.persistAccount("submitter", ByteArray(32) { 1 })
        val moderatorId = entityManager.persistAccount("moderator", ByteArray(32) { 2 })

        assertCheckViolation("ck_moderation_status_fields") {
            moderationRepository.saveAndFlush(
                ModerationEntry(
                    status = ModerationStatus.PENDING,
                    operation = ModerationOperation.CREATE,
                    resourceType = ModerationResourceType.DISH,
                    resourceId = null,
                    payload = """{"name":"米饭","stallId":1}""",
                    submitterId = submitterId,
                    moderatorId = moderatorId,
                    createdAt = Instant.parse("2026-01-01T00:00:00Z")
                )
            )
        }
    }

    @Test
    fun saveAndFlush_shouldRejectApprovedWithRejectReason() {
        val submitterId = entityManager.persistAccount("submitter", ByteArray(32) { 1 })
        val moderatorId = entityManager.persistAccount("moderator", ByteArray(32) { 2 })
        val now = Instant.parse("2026-01-01T00:00:00Z")

        assertCheckViolation("ck_moderation_status_fields") {
            moderationRepository.saveAndFlush(
                ModerationEntry(
                    status = ModerationStatus.APPROVED,
                    operation = ModerationOperation.UPDATE,
                    resourceType = ModerationResourceType.DISH,
                    resourceId = 1L,
                    payload = """{"name":"米饭","stallId":1}""",
                    rejectReason = "不应存在原因",
                    submitterId = submitterId,
                    moderatorId = moderatorId,
                    createdAt = now,
                    moderatedAt = now.plusSeconds(60)
                )
            )
        }
    }

    @Test
    fun saveAndFlush_shouldRejectRejectedWithoutModeratedAt() {
        val submitterId = entityManager.persistAccount("submitter", ByteArray(32) { 1 })
        val moderatorId = entityManager.persistAccount("moderator", ByteArray(32) { 2 })

        assertCheckViolation("ck_moderation_status_fields") {
            moderationRepository.saveAndFlush(
                ModerationEntry(
                    status = ModerationStatus.REJECTED,
                    operation = ModerationOperation.CREATE,
                    resourceType = ModerationResourceType.DISH,
                    resourceId = null,
                    payload = """{"name":"米饭","stallId":1}""",
                    submitterId = submitterId,
                    moderatorId = moderatorId,
                    createdAt = Instant.parse("2026-01-01T00:00:00Z"),
                    moderatedAt = null
                )
            )
        }
    }

    private fun assertCheckViolation(constraintName: String, action: () -> Unit) {
        val exception = assertThrows(DataIntegrityViolationException::class.java) {
            action()
        }
        val violation = generateSequence(exception as Throwable) { it.cause }
            .filterIsInstance<ConstraintViolationException>()
            .firstOrNull {
                it.kind == ConstraintKind.CHECK &&
                    it.constraintName?.substringAfterLast('.')?.equals(constraintName, ignoreCase = true) == true
            }
        assertTrue(violation != null) {
            "Expected CHECK constraint violation for '$constraintName', but got: ${exception.message}"
        }
    }
}

@Import(MySqlContainerConfig::class)
class MySqlModerationRepositoryTest : ModerationRepositoryTest()

@Import(PostgresContainerConfig::class)
class PostgresModerationRepositoryTest : ModerationRepositoryTest()
