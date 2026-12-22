package com.rubp.whattoeat.server.feature.stall.service

import com.rubp.whattoeat.server.feature.audit.service.AdminAuditService
import com.rubp.whattoeat.server.feature.location.service.LocationService
import com.rubp.whattoeat.server.feature.moderation.service.ModerationService
import com.rubp.whattoeat.server.feature.stall.exception.StallSlotOccupiedException
import com.rubp.whattoeat.server.feature.stall.model.ChangeStallActiveRequest
import com.rubp.whattoeat.server.feature.stall.model.ChangeStallPositionRequest
import com.rubp.whattoeat.server.feature.stall.model.CreateStallRequest
import com.rubp.whattoeat.server.testsupport.MySqlContainerConfig
import com.rubp.whattoeat.server.testsupport.PostgresContainerConfig
import com.rubp.whattoeat.server.testsupport.RepositoryIntegrationTest
import com.rubp.whattoeat.server.testsupport.persistLocation
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.clearInvocations
import org.mockito.Mockito.verifyNoInteractions
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.transaction.TestTransaction

@RepositoryIntegrationTest
@Import(StallAdminService::class, StallService::class, LocationService::class)
abstract class StallPositionIntegrationTest {
    @Autowired
    private lateinit var entityManager: TestEntityManager

    @Autowired
    private lateinit var admin: StallAdminService

    @Autowired
    private lateinit var stalls: StallService

    @MockitoBean
    private lateinit var audit: AdminAuditService

    @MockitoBean
    private lateinit var moderation: ModerationService

    @Test
    fun moveOrActivate_shouldRejectConflictWithoutChangingOrAuditingTheStall() {
        val from = entityManager.persistLocation()
        val to = entityManager.persistLocation("第二校区")
        val stall = admin.createStall(CreateStallRequest(setOf(19, 16), "面馆", from))
        val other = admin.createStall(CreateStallRequest(setOf(16), "饭馆", to))
        val inactive = admin.createStall(CreateStallRequest(setOf(3, 16), "粥铺", to))
        admin.changeStallActive(stall.id, ChangeStallActiveRequest(true))
        admin.changeStallActive(other.id, ChangeStallActiveRequest(true))

        TestTransaction.flagForCommit()
        TestTransaction.end()
        clearInvocations(audit)

        assertThrows(StallSlotOccupiedException::class.java) {
            admin.changeStallPosition(stall.id, ChangeStallPositionRequest(to, setOf(3, 16)))
        }
        assertThrows(StallSlotOccupiedException::class.java) {
            admin.changeStallActive(inactive.id, ChangeStallActiveRequest(true))
        }
        verifyNoInteractions(audit)
        assertEquals(stall.copy(active = true), admin.getStall(stall.id))
        assertEquals(inactive, admin.getStall(inactive.id))

        admin.changeStallPosition(stall.id, ChangeStallPositionRequest(to, setOf(7, 3)))
        val moved = stalls.getStall(stall.id)
        assertEquals(to, moved.locationId)
        assertEquals(listOf(3, 7), moved.slots)
        assertEquals(listOf(stall.id, other.id), stalls.listStalls(null, to).map { it.id })
    }

    @Test
    fun moveOrActivate_shouldIgnoreOwnSlotsAndInactiveStalls() {
        val locationId = entityManager.persistLocation()
        val stall = admin.createStall(CreateStallRequest(setOf(16), "面馆", locationId))
        val inactive = admin.createStall(CreateStallRequest(setOf(19), "饭馆", locationId))
        admin.changeStallActive(stall.id, ChangeStallActiveRequest(true))

        admin.changeStallPosition(inactive.id, ChangeStallPositionRequest(locationId, setOf(16, 19)))
        admin.changeStallPosition(stall.id, ChangeStallPositionRequest(locationId, setOf(16, 19)))
        admin.changeStallActive(stall.id, ChangeStallActiveRequest(true))

        entityManager.clear()
        assertEquals(listOf(16, 19), stalls.getStall(stall.id).slots)
        assertEquals(inactive.copy(slots = listOf(16, 19)), admin.getStall(inactive.id))
    }
}

@Import(MySqlContainerConfig::class)
class MySqlStallPositionIntegrationTest : StallPositionIntegrationTest()

@Import(PostgresContainerConfig::class)
class PostgresStallPositionIntegrationTest : StallPositionIntegrationTest()
